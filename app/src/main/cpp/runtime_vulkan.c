#include "runtime_vulkan.h"
#include "spirv_validator.h"
#include "vk_dispatch.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static void set_vk_err(char *buf, size_t cap, const char *msg) {
    if (buf && cap > 0) {
        snprintf(buf, cap, "%s", msg);
    }
}

#if !defined(__ANDROID__)

int dn_vulkan_probe(DnVulkanProbeResult *out_result) {
    if (!out_result) {
        return -1;
    }
    memset(out_result, 0, sizeof(*out_result));
    snprintf(out_result->device_type, sizeof(out_result->device_type), "%s", "UNKNOWN");
    snprintf(out_result->error, sizeof(out_result->error), "%s", "Android Vulkan loader disabled on non-Android host build");
    return 0;
}

int dn_vulkan_exec_vec_transform_i32(
    const uint8_t *spirv_bytes,
    size_t spirv_size,
    const int32_t *in_data,
    int32_t *out_data,
    uint32_t count,
    char *err_buf,
    size_t err_cap
) {
    if (!in_data || !out_data || count == 0) {
        set_vk_err(err_buf, err_cap, "Invalid Vulkan compute arguments");
        return -1;
    }
    if (dn_spirv_validate_compute(spirv_bytes, spirv_size, err_buf, err_cap) != 0) {
        return -2;
    }
    set_vk_err(err_buf, err_cap, "Vulkan compute unavailable on non-Android host build");
    return -3;
}

void dn_vulkan_context_reset(void) {
    /* No persistent context exists on non-Android host builds. */
}

#else

#define VK_NO_PROTOTYPES 1
#include <dlfcn.h>
#include <pthread.h>
#include <vulkan/vulkan.h>

#include "vk_pool_core.h"

static const uint64_t DN_VK_FENCE_TIMEOUT_NS = 5000000000ULL; /* 5 seconds */
static const uint32_t DN_VK_MAX_ELEMENTS = 1048576u;          /* 4 MiB per buffer safety cap */

static const char *device_type_label(VkPhysicalDeviceType t) {
    switch (t) {
        case VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU: return "INTEGRATED_GPU";
        case VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU: return "DISCRETE_GPU";
        case VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU: return "VIRTUAL_GPU";
        case VK_PHYSICAL_DEVICE_TYPE_CPU: return "CPU";
        default: return "OTHER";
    }
}

static int select_physical_device(
    VkInstance instance,
    PFN_vkEnumeratePhysicalDevices fn_enum_phys,
    PFN_vkGetPhysicalDeviceProperties fn_get_props,
    PFN_vkGetPhysicalDeviceQueueFamilyProperties fn_get_qf,
    int require_compute,
    VkPhysicalDevice *out_phys,
    VkPhysicalDeviceProperties *out_props,
    uint32_t *out_total_count,
    int *out_has_graphics,
    int *out_has_compute,
    uint32_t *out_compute_qf
) {
    uint32_t count = 0;
    if (fn_enum_phys(instance, &count, NULL) != VK_SUCCESS || count == 0) {
        *out_total_count = 0;
        return -1;
    }
    if (count > 16u) {
        count = 16u;
    }
    VkPhysicalDevice devices[16];
    if (fn_enum_phys(instance, &count, devices) != VK_SUCCESS || count == 0) {
        *out_total_count = 0;
        return -1;
    }
    *out_total_count = count;

    int chosen_idx = -1;
    int best_score = -1;
    int chosen_gfx = 0;
    int chosen_cmp = 0;
    uint32_t chosen_qf = 0;
    VkPhysicalDeviceProperties chosen_props;
    memset(&chosen_props, 0, sizeof(chosen_props));

    for (uint32_t i = 0; i < count; ++i) {
        VkPhysicalDeviceProperties props;
        fn_get_props(devices[i], &props);

        uint32_t qf_count = 0;
        fn_get_qf(devices[i], &qf_count, NULL);
        if (qf_count > 32u) {
            qf_count = 32u;
        }
        VkQueueFamilyProperties qfs[32];
        if (qf_count > 0) {
            fn_get_qf(devices[i], &qf_count, qfs);
        }

        int has_gfx = 0;
        int has_cmp = 0;
        uint32_t cmp_qf = 0;
        for (uint32_t q = 0; q < qf_count; ++q) {
            if (qfs[q].queueCount == 0) continue;
            if ((qfs[q].queueFlags & VK_QUEUE_GRAPHICS_BIT) != 0) has_gfx = 1;
            if ((qfs[q].queueFlags & VK_QUEUE_COMPUTE_BIT) != 0 && !has_cmp) {
                has_cmp = 1;
                cmp_qf = q;
            }
        }
        if (require_compute && !has_cmp) {
            continue;
        }
        /* Capability-based device type preference (never marketing name). */
        int score = 0;
        if (has_cmp) score += 100;
        if (props.deviceType == VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU) score += 30;
        else if (props.deviceType == VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU) score += 20;
        else if (props.deviceType == VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU) score += 10;

        if (score > best_score) {
            best_score = score;
            chosen_idx = (int)i;
            chosen_gfx = has_gfx;
            chosen_cmp = has_cmp;
            chosen_qf = cmp_qf;
            chosen_props = props;
        }
    }

    if (chosen_idx < 0) {
        return -1;
    }
    *out_phys = devices[chosen_idx];
    *out_props = chosen_props;
    *out_has_graphics = chosen_gfx;
    *out_has_compute = chosen_cmp;
    *out_compute_qf = chosen_qf;
    return 0;
}

static VkInstance create_minimal_instance(PFN_vkGetInstanceProcAddr gipa, VkResult *out_res) {
    PFN_vkCreateInstance fn_create = (PFN_vkCreateInstance)gipa(NULL, "vkCreateInstance");
    if (!fn_create) {
        *out_res = VK_ERROR_INITIALIZATION_FAILED;
        return VK_NULL_HANDLE;
    }
    VkApplicationInfo app_info;
    memset(&app_info, 0, sizeof(app_info));
    app_info.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app_info.pApplicationName = "DroidNux";
    app_info.applicationVersion = VK_MAKE_VERSION(0, 3, 0);
    app_info.pEngineName = "DroidNuxRuntime";
    app_info.engineVersion = VK_MAKE_VERSION(0, 3, 0);
    app_info.apiVersion = VK_API_VERSION_1_0;

    VkInstanceCreateInfo ci;
    memset(&ci, 0, sizeof(ci));
    ci.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    ci.pApplicationInfo = &app_info;

    VkInstance instance = VK_NULL_HANDLE;
    *out_res = fn_create(&ci, NULL, &instance);
    return (*out_res == VK_SUCCESS) ? instance : VK_NULL_HANDLE;
}

/* ---------------------------------------------------------------------------
 * GPU-03 slice A: persistent process-wide Vulkan compute context.
 *
 * The context caches: loader handle, instance, physical device selection,
 * logical device + compute queue, every function pointer, the command pool,
 * the persistently-mapped host-visible buffer pool (grow-only capacity) and a
 * small SPIR-V-hash-keyed pipeline cache (approximate LRU, host-testable core
 * in vk_pool_core.h).
 *
 * Failure policy (identical honesty to the pre-pool implementation):
 *  - A Vulkan error on a per-call object destroys only the per-call objects.
 *  - A Vulkan error that may poison the context (device loss, or any failure
 *    on a cached object) destroys the whole context when a device-idle drain
 *    confirms the GPU is idle; the next dispatch transparently rebuilds it.
 *  - If completion cannot be confirmed, the context is quarantined: it is
 *    never reused and never destroyed (deliberate retain, as before).
 *  - In every failure case exec still returns the same error code family the
 *    broker already maps to UNSUPPORTED/CPU fallback.
 * ------------------------------------------------------------------------- */

typedef struct DnVkPipelineObjects {
    VkDescriptorSetLayout dsl;
    VkPipelineLayout pl;
    VkShaderModule shader;
    VkPipeline pipeline;
    size_t spirv_size;
} DnVkPipelineObjects;

typedef struct DnVkContext {
    int valid;       /* fully initialized; reusable */
    int quarantined; /* completion was unconfirmed; never reuse, never destroy */
    void *lib;
    PFN_vkGetInstanceProcAddr gipa;
    VkInstance instance;
    PFN_vkDestroyInstance fn_destroy_inst;
    PFN_vkEnumeratePhysicalDevices fn_enum_phys;
    PFN_vkGetPhysicalDeviceProperties fn_get_props;
    PFN_vkGetPhysicalDeviceQueueFamilyProperties fn_get_qf;
    PFN_vkGetPhysicalDeviceMemoryProperties fn_get_mem;
    PFN_vkCreateDevice fn_create_dev;
    PFN_vkGetDeviceProcAddr gdpa;
    VkPhysicalDevice phys;
    VkPhysicalDeviceProperties props;
    VkPhysicalDeviceMemoryProperties mem_props;
    uint32_t cmp_qf;
    VkDevice device;
    VkQueue queue;
    VkCommandPool cpool;
    /* device-level functions */
    PFN_vkDestroyDevice fn_destroy_dev;
    PFN_vkGetDeviceQueue fn_get_queue;
    PFN_vkCreateBuffer fn_create_buf;
    PFN_vkDestroyBuffer fn_destroy_buf;
    PFN_vkGetBufferMemoryRequirements fn_buf_reqs;
    PFN_vkAllocateMemory fn_alloc_mem;
    PFN_vkFreeMemory fn_free_mem;
    PFN_vkBindBufferMemory fn_bind_mem;
    PFN_vkMapMemory fn_map_mem;
    PFN_vkUnmapMemory fn_unmap_mem;
    PFN_vkCreateDescriptorSetLayout fn_create_dsl;
    PFN_vkDestroyDescriptorSetLayout fn_destroy_dsl;
    PFN_vkCreatePipelineLayout fn_create_pl;
    PFN_vkDestroyPipelineLayout fn_destroy_pl;
    PFN_vkCreateShaderModule fn_create_shader;
    PFN_vkDestroyShaderModule fn_destroy_shader;
    PFN_vkCreateComputePipelines fn_create_pipes;
    PFN_vkDestroyPipeline fn_destroy_pipe;
    PFN_vkCreateDescriptorPool fn_create_dpool;
    PFN_vkDestroyDescriptorPool fn_destroy_dpool;
    PFN_vkAllocateDescriptorSets fn_alloc_ds;
    PFN_vkUpdateDescriptorSets fn_update_ds;
    PFN_vkCreateCommandPool fn_create_cpool;
    PFN_vkDestroyCommandPool fn_destroy_cpool;
    PFN_vkAllocateCommandBuffers fn_alloc_cb;
    PFN_vkFreeCommandBuffers fn_free_cb;
    PFN_vkBeginCommandBuffer fn_begin_cb;
    PFN_vkEndCommandBuffer fn_end_cb;
    PFN_vkCmdBindPipeline fn_cmd_bind_pipe;
    PFN_vkCmdBindDescriptorSets fn_cmd_bind_ds;
    PFN_vkCmdPushConstants fn_cmd_push;
    PFN_vkCmdDispatch fn_cmd_dispatch;
    PFN_vkCmdPipelineBarrier fn_cmd_barrier;
    PFN_vkCreateFence fn_create_fence;
    PFN_vkDestroyFence fn_destroy_fence;
    PFN_vkQueueSubmit fn_submit;
    PFN_vkWaitForFences fn_wait_fences;
    PFN_vkDeviceWaitIdle fn_device_wait_idle;
    /* persistent buffer pool */
    VkBuffer in_buf;
    VkBuffer out_buf;
    VkDeviceMemory in_mem;
    VkDeviceMemory out_mem;
    void *mapped_in;
    void *mapped_out;
    VkDeviceSize capacity_bytes;
    /* pipeline cache */
    DnVkPipelineKey pipe_keys[DN_VK_PIPELINE_CACHE_MAX];
    DnVkPipelineObjects pipe_objs[DN_VK_PIPELINE_CACHE_MAX];
    uint32_t dispatch_count;
} DnVkContext;

static DnVkContext g_ctx;
static pthread_mutex_t g_ctx_lock = PTHREAD_MUTEX_INITIALIZER;

static uint32_t find_memory_type(
    const VkPhysicalDeviceMemoryProperties *mem_props,
    uint32_t type_bits,
    VkMemoryPropertyFlags required_flags
) {
    for (uint32_t i = 0; i < mem_props->memoryTypeCount; ++i) {
        if ((type_bits & (1u << i)) != 0u &&
            (mem_props->memoryTypes[i].propertyFlags & required_flags) == required_flags) {
            return i;
        }
    }
    return UINT32_MAX;
}

/* Destroys a filled context. Call only when the GPU is confirmed idle. */
static void context_destroy(DnVkContext *c) {
    if (c->device != VK_NULL_HANDLE) {
        for (int i = 0; i < DN_VK_PIPELINE_CACHE_MAX; ++i) {
            DnVkPipelineObjects *o = &c->pipe_objs[i];
            if (o->pipeline != VK_NULL_HANDLE && c->fn_destroy_pipe) c->fn_destroy_pipe(c->device, o->pipeline, NULL);
            if (o->shader != VK_NULL_HANDLE && c->fn_destroy_shader) c->fn_destroy_shader(c->device, o->shader, NULL);
            if (o->pl != VK_NULL_HANDLE && c->fn_destroy_pl) c->fn_destroy_pl(c->device, o->pl, NULL);
            if (o->dsl != VK_NULL_HANDLE && c->fn_destroy_dsl) c->fn_destroy_dsl(c->device, o->dsl, NULL);
        }
        if (c->mapped_in && c->fn_unmap_mem) c->fn_unmap_mem(c->device, c->in_mem);
        if (c->mapped_out && c->fn_unmap_mem) c->fn_unmap_mem(c->device, c->out_mem);
        if (c->in_buf != VK_NULL_HANDLE && c->fn_destroy_buf) c->fn_destroy_buf(c->device, c->in_buf, NULL);
        if (c->out_buf != VK_NULL_HANDLE && c->fn_destroy_buf) c->fn_destroy_buf(c->device, c->out_buf, NULL);
        if (c->in_mem != VK_NULL_HANDLE && c->fn_free_mem) c->fn_free_mem(c->device, c->in_mem, NULL);
        if (c->out_mem != VK_NULL_HANDLE && c->fn_free_mem) c->fn_free_mem(c->device, c->out_mem, NULL);
        if (c->cpool != VK_NULL_HANDLE && c->fn_destroy_cpool) c->fn_destroy_cpool(c->device, c->cpool, NULL);
        if (c->fn_destroy_dev) c->fn_destroy_dev(c->device, NULL);
    }
    if (c->instance != VK_NULL_HANDLE && c->fn_destroy_inst) c->fn_destroy_inst(c->instance, NULL);
    if (c->lib) dlclose(c->lib);
    memset(c, 0, sizeof(*c));
}

/*
 * (Re)builds the context. On any failure the partial context is destroyed and
 * an error message is set; returns the exec rc family: -3 loader/instance,
 * -4 device selection/limits, -5 device/queue/command-pool creation.
 */
static int context_init(DnVkContext *c, char *err_buf, size_t err_cap) {
    memset(c, 0, sizeof(*c));

    c->lib = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!c->lib) {
        set_vk_err(err_buf, err_cap, "libvulkan.so unavailable");
        return -3;
    }
    c->gipa = (PFN_vkGetInstanceProcAddr)dlsym(c->lib, "vkGetInstanceProcAddr");
    if (!c->gipa) {
        set_vk_err(err_buf, err_cap, "vkGetInstanceProcAddr missing");
        context_destroy(c);
        return -3;
    }

    VkResult vk_res = VK_SUCCESS;
    c->instance = create_minimal_instance(c->gipa, &vk_res);
    if (c->instance == VK_NULL_HANDLE) {
        char msg[128];
        snprintf(msg, sizeof(msg), "vkCreateInstance failed (%d)", (int)vk_res);
        set_vk_err(err_buf, err_cap, msg);
        context_destroy(c);
        return -3;
    }

    c->fn_destroy_inst = (PFN_vkDestroyInstance)c->gipa(c->instance, "vkDestroyInstance");
    c->fn_enum_phys = (PFN_vkEnumeratePhysicalDevices)c->gipa(c->instance, "vkEnumeratePhysicalDevices");
    c->fn_get_props = (PFN_vkGetPhysicalDeviceProperties)c->gipa(c->instance, "vkGetPhysicalDeviceProperties");
    c->fn_get_qf = (PFN_vkGetPhysicalDeviceQueueFamilyProperties)c->gipa(c->instance, "vkGetPhysicalDeviceQueueFamilyProperties");
    c->fn_get_mem = (PFN_vkGetPhysicalDeviceMemoryProperties)c->gipa(c->instance, "vkGetPhysicalDeviceMemoryProperties");
    c->fn_create_dev = (PFN_vkCreateDevice)c->gipa(c->instance, "vkCreateDevice");
    c->gdpa = (PFN_vkGetDeviceProcAddr)c->gipa(c->instance, "vkGetDeviceProcAddr");
    if (!c->fn_enum_phys || !c->fn_get_props || !c->fn_get_qf || !c->fn_get_mem || !c->fn_create_dev || !c->gdpa) {
        set_vk_err(err_buf, err_cap, "Required Vulkan instance functions missing");
        context_destroy(c);
        return -3;
    }

    uint32_t total_count = 0;
    int has_gfx = 0;
    int has_cmp = 0;
    if (select_physical_device(
            c->instance, c->fn_enum_phys, c->fn_get_props, c->fn_get_qf, 1,
            &c->phys, &c->props, &total_count, &has_gfx, &has_cmp, &c->cmp_qf) != 0) {
        set_vk_err(err_buf, err_cap, "No Vulkan physical device exposes VK_QUEUE_COMPUTE_BIT");
        context_destroy(c);
        return -4;
    }
    if (c->props.limits.maxPushConstantsSize < 4u) {
        set_vk_err(err_buf, err_cap, "Device Vulkan push-constant limit insufficient for workload");
        context_destroy(c);
        return -4;
    }
    c->fn_get_mem(c->phys, &c->mem_props);

    float q_prio = 1.0f;
    VkDeviceQueueCreateInfo qci;
    memset(&qci, 0, sizeof(qci));
    qci.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
    qci.queueFamilyIndex = c->cmp_qf;
    qci.queueCount = 1;
    qci.pQueuePriorities = &q_prio;

    VkDeviceCreateInfo dci;
    memset(&dci, 0, sizeof(dci));
    dci.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
    dci.queueCreateInfoCount = 1;
    dci.pQueueCreateInfos = &qci;

    if (c->fn_create_dev(c->phys, &dci, NULL, &c->device) != VK_SUCCESS || c->device == VK_NULL_HANDLE) {
        set_vk_err(err_buf, err_cap, "vkCreateDevice failed");
        context_destroy(c);
        return -5;
    }

#define DN_LOAD_DEV_FN(name, member) \
    do { \
        c->member = (PFN_vk##name)c->gdpa(c->device, "vk" #name); \
        if (!c->member) { \
            char _msg[160]; \
            snprintf(_msg, sizeof(_msg), "Required Vulkan device function vk" #name " missing"); \
            set_vk_err(err_buf, err_cap, _msg); \
            context_destroy(c); \
            return -5; \
        } \
    } while (0)

    DN_LOAD_DEV_FN(DestroyDevice, fn_destroy_dev);
    DN_LOAD_DEV_FN(GetDeviceQueue, fn_get_queue);
    DN_LOAD_DEV_FN(CreateBuffer, fn_create_buf);
    DN_LOAD_DEV_FN(DestroyBuffer, fn_destroy_buf);
    DN_LOAD_DEV_FN(GetBufferMemoryRequirements, fn_buf_reqs);
    DN_LOAD_DEV_FN(AllocateMemory, fn_alloc_mem);
    DN_LOAD_DEV_FN(FreeMemory, fn_free_mem);
    DN_LOAD_DEV_FN(BindBufferMemory, fn_bind_mem);
    DN_LOAD_DEV_FN(MapMemory, fn_map_mem);
    DN_LOAD_DEV_FN(UnmapMemory, fn_unmap_mem);
    DN_LOAD_DEV_FN(CreateDescriptorSetLayout, fn_create_dsl);
    DN_LOAD_DEV_FN(DestroyDescriptorSetLayout, fn_destroy_dsl);
    DN_LOAD_DEV_FN(CreatePipelineLayout, fn_create_pl);
    DN_LOAD_DEV_FN(DestroyPipelineLayout, fn_destroy_pl);
    DN_LOAD_DEV_FN(CreateShaderModule, fn_create_shader);
    DN_LOAD_DEV_FN(DestroyShaderModule, fn_destroy_shader);
    DN_LOAD_DEV_FN(CreateComputePipelines, fn_create_pipes);
    DN_LOAD_DEV_FN(DestroyPipeline, fn_destroy_pipe);
    DN_LOAD_DEV_FN(CreateDescriptorPool, fn_create_dpool);
    DN_LOAD_DEV_FN(DestroyDescriptorPool, fn_destroy_dpool);
    DN_LOAD_DEV_FN(AllocateDescriptorSets, fn_alloc_ds);
    DN_LOAD_DEV_FN(UpdateDescriptorSets, fn_update_ds);
    DN_LOAD_DEV_FN(CreateCommandPool, fn_create_cpool);
    DN_LOAD_DEV_FN(DestroyCommandPool, fn_destroy_cpool);
    DN_LOAD_DEV_FN(AllocateCommandBuffers, fn_alloc_cb);
    DN_LOAD_DEV_FN(FreeCommandBuffers, fn_free_cb);
    DN_LOAD_DEV_FN(BeginCommandBuffer, fn_begin_cb);
    DN_LOAD_DEV_FN(EndCommandBuffer, fn_end_cb);
    DN_LOAD_DEV_FN(CmdBindPipeline, fn_cmd_bind_pipe);
    DN_LOAD_DEV_FN(CmdBindDescriptorSets, fn_cmd_bind_ds);
    DN_LOAD_DEV_FN(CmdPushConstants, fn_cmd_push);
    DN_LOAD_DEV_FN(CmdDispatch, fn_cmd_dispatch);
    DN_LOAD_DEV_FN(CmdPipelineBarrier, fn_cmd_barrier);
    DN_LOAD_DEV_FN(CreateFence, fn_create_fence);
    DN_LOAD_DEV_FN(DestroyFence, fn_destroy_fence);
    DN_LOAD_DEV_FN(QueueSubmit, fn_submit);
    DN_LOAD_DEV_FN(WaitForFences, fn_wait_fences);
    DN_LOAD_DEV_FN(DeviceWaitIdle, fn_device_wait_idle);
#undef DN_LOAD_DEV_FN

    c->fn_get_queue(c->device, c->cmp_qf, 0, &c->queue);
    if (c->queue == VK_NULL_HANDLE) {
        set_vk_err(err_buf, err_cap, "vkGetDeviceQueue returned no compute queue");
        context_destroy(c);
        return -5;
    }

    VkCommandPoolCreateInfo cp_ci;
    memset(&cp_ci, 0, sizeof(cp_ci));
    cp_ci.sType = VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO;
    cp_ci.queueFamilyIndex = c->cmp_qf;
    if (c->fn_create_cpool(c->device, &cp_ci, NULL, &c->cpool) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateCommandPool failed");
        context_destroy(c);
        return -5;
    }

    c->valid = 1;
    return 0;
}

/*
 * Grows the persistent host-visible buffer pair to at least needed_bytes.
 * Called with the mutex held and the GPU idle (previous dispatch awaited).
 * Returns 0 on success (buffers exist and are persistently mapped), -6 on
 * failure (context is then destroyed; next call rebuilds it).
 */
static int buffers_ensure(DnVkContext *c, VkDeviceSize needed_bytes, char *err_buf, size_t err_cap) {
    if (c->capacity_bytes >= needed_bytes && c->mapped_in && c->mapped_out) {
        return 0;
    }
    /* Free the old pair first (grow-only policy, previous dispatch completed). */
    if (c->mapped_in) c->fn_unmap_mem(c->device, c->in_mem);
    if (c->mapped_out) c->fn_unmap_mem(c->device, c->out_mem);
    if (c->in_buf != VK_NULL_HANDLE) c->fn_destroy_buf(c->device, c->in_buf, NULL);
    if (c->out_buf != VK_NULL_HANDLE) c->fn_destroy_buf(c->device, c->out_buf, NULL);
    if (c->in_mem != VK_NULL_HANDLE) c->fn_free_mem(c->device, c->in_mem, NULL);
    if (c->out_mem != VK_NULL_HANDLE) c->fn_free_mem(c->device, c->out_mem, NULL);
    c->in_buf = VK_NULL_HANDLE;
    c->out_buf = VK_NULL_HANDLE;
    c->in_mem = VK_NULL_HANDLE;
    c->out_mem = VK_NULL_HANDLE;
    c->mapped_in = NULL;
    c->mapped_out = NULL;
    c->capacity_bytes = 0;

    VkBufferCreateInfo bci;
    memset(&bci, 0, sizeof(bci));
    bci.sType = VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO;
    bci.size = needed_bytes;
    bci.usage = VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;
    bci.sharingMode = VK_SHARING_MODE_EXCLUSIVE;

    if (c->fn_create_buf(c->device, &bci, NULL, &c->in_buf) != VK_SUCCESS ||
        c->fn_create_buf(c->device, &bci, NULL, &c->out_buf) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateBuffer failed");
        context_destroy(c);
        c->valid = 0;
        return -6;
    }

    VkMemoryRequirements in_req, out_req;
    c->fn_buf_reqs(c->device, c->in_buf, &in_req);
    c->fn_buf_reqs(c->device, c->out_buf, &out_req);

    VkMemoryPropertyFlags host_flags = VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
    uint32_t in_type = find_memory_type(&c->mem_props, in_req.memoryTypeBits, host_flags);
    uint32_t out_type = find_memory_type(&c->mem_props, out_req.memoryTypeBits, host_flags);
    if (in_type == UINT32_MAX || out_type == UINT32_MAX) {
        set_vk_err(err_buf, err_cap, "No HOST_VISIBLE|HOST_COHERENT Vulkan memory type found");
        context_destroy(c);
        c->valid = 0;
        return -6;
    }

    VkMemoryAllocateInfo mai_in;
    memset(&mai_in, 0, sizeof(mai_in));
    mai_in.sType = VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO;
    mai_in.allocationSize = in_req.size;
    mai_in.memoryTypeIndex = in_type;

    VkMemoryAllocateInfo mai_out;
    memset(&mai_out, 0, sizeof(mai_out));
    mai_out.sType = VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO;
    mai_out.allocationSize = out_req.size;
    mai_out.memoryTypeIndex = out_type;

    if (c->fn_alloc_mem(c->device, &mai_in, NULL, &c->in_mem) != VK_SUCCESS ||
        c->fn_alloc_mem(c->device, &mai_out, NULL, &c->out_mem) != VK_SUCCESS ||
        c->fn_bind_mem(c->device, c->in_buf, c->in_mem, 0) != VK_SUCCESS ||
        c->fn_bind_mem(c->device, c->out_buf, c->out_mem, 0) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "Vulkan memory allocation or bind failed");
        context_destroy(c);
        c->valid = 0;
        return -6;
    }

    if (c->fn_map_mem(c->device, c->in_mem, 0, VK_WHOLE_SIZE, 0, &c->mapped_in) != VK_SUCCESS || !c->mapped_in ||
        c->fn_map_mem(c->device, c->out_mem, 0, VK_WHOLE_SIZE, 0, &c->mapped_out) != VK_SUCCESS || !c->mapped_out) {
        set_vk_err(err_buf, err_cap, "Persistent vkMapMemory failed");
        context_destroy(c);
        c->valid = 0;
        return -6;
    }

    c->capacity_bytes = needed_bytes;
    return 0;
}

/*
 * Returns the cache slot carrying a usable pipeline for this SPIR-V, creating
 * (or replacing the LRU victim for) it when needed. Call with the mutex held.
 * Returns slot index >= 0, or -5 with err set (context destroyed).
 */
static int pipeline_for(DnVkContext *c, const uint8_t *spirv_bytes, size_t spirv_size, char *err_buf, size_t err_cap) {
    uint64_t hash = dn_vk_spirv_hash64(spirv_bytes, spirv_size);
    int slot = dn_vk_pipeline_cache_slot(c->pipe_keys, hash);
    DnVkPipelineKey *key = &c->pipe_keys[slot];
    DnVkPipelineObjects *o = &c->pipe_objs[slot];

    if (key->spirv_hash == hash && o->pipeline != VK_NULL_HANDLE && o->spirv_size == spirv_size) {
        return slot; /* cache hit */
    }

    /* Miss (or victim): destroy the previous entry's objects. */
    if (o->pipeline != VK_NULL_HANDLE) c->fn_destroy_pipe(c->device, o->pipeline, NULL);
    if (o->shader != VK_NULL_HANDLE) c->fn_destroy_shader(c->device, o->shader, NULL);
    if (o->pl != VK_NULL_HANDLE) c->fn_destroy_pl(c->device, o->pl, NULL);
    if (o->dsl != VK_NULL_HANDLE) c->fn_destroy_dsl(c->device, o->dsl, NULL);
    memset(o, 0, sizeof(*o));
    key->spirv_hash = hash;

    VkDescriptorSetLayoutBinding bindings[2];
    memset(bindings, 0, sizeof(bindings));
    bindings[0].binding = 0;
    bindings[0].descriptorType = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    bindings[0].descriptorCount = 1;
    bindings[0].stageFlags = VK_SHADER_STAGE_COMPUTE_BIT;
    bindings[1].binding = 1;
    bindings[1].descriptorType = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    bindings[1].descriptorCount = 1;
    bindings[1].stageFlags = VK_SHADER_STAGE_COMPUTE_BIT;

    VkDescriptorSetLayoutCreateInfo dsl_ci;
    memset(&dsl_ci, 0, sizeof(dsl_ci));
    dsl_ci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO;
    dsl_ci.bindingCount = 2;
    dsl_ci.pBindings = bindings;
    if (c->fn_create_dsl(c->device, &dsl_ci, NULL, &o->dsl) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateDescriptorSetLayout failed");
        context_destroy(c);
        c->valid = 0;
        return -5;
    }

    VkPushConstantRange pcr;
    pcr.stageFlags = VK_SHADER_STAGE_COMPUTE_BIT;
    pcr.offset = 0;
    pcr.size = sizeof(uint32_t);

    VkPipelineLayoutCreateInfo pl_ci;
    memset(&pl_ci, 0, sizeof(pl_ci));
    pl_ci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
    pl_ci.setLayoutCount = 1;
    pl_ci.pSetLayouts = &o->dsl;
    pl_ci.pushConstantRangeCount = 1;
    pl_ci.pPushConstantRanges = &pcr;
    if (c->fn_create_pl(c->device, &pl_ci, NULL, &o->pl) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreatePipelineLayout failed");
        context_destroy(c);
        c->valid = 0;
        return -5;
    }

    /* Copy SPIR-V into aligned uint32_t buffer before vkCreateShaderModule. */
    uint32_t *aligned_code = (uint32_t *)malloc(spirv_size);
    if (!aligned_code) {
        set_vk_err(err_buf, err_cap, "Out of memory copying SPIR-V module");
        context_destroy(c);
        c->valid = 0;
        return -5;
    }
    memcpy(aligned_code, spirv_bytes, spirv_size);

    VkShaderModuleCreateInfo sm_ci;
    memset(&sm_ci, 0, sizeof(sm_ci));
    sm_ci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
    sm_ci.codeSize = spirv_size;
    sm_ci.pCode = aligned_code;
    VkResult sm_res = c->fn_create_shader(c->device, &sm_ci, NULL, &o->shader);
    free(aligned_code);
    if (sm_res != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateShaderModule rejected SPIR-V");
        context_destroy(c);
        c->valid = 0;
        return -5;
    }

    VkComputePipelineCreateInfo cp_ci;
    memset(&cp_ci, 0, sizeof(cp_ci));
    cp_ci.sType = VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO;
    cp_ci.stage.sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
    cp_ci.stage.stage = VK_SHADER_STAGE_COMPUTE_BIT;
    cp_ci.stage.module = o->shader;
    cp_ci.stage.pName = "main";
    cp_ci.layout = o->pl;
    if (c->fn_create_pipes(c->device, VK_NULL_HANDLE, 1, &cp_ci, NULL, &o->pipeline) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateComputePipelines failed");
        context_destroy(c);
        c->valid = 0;
        return -5;
    }

    o->spirv_size = spirv_size;
    return slot;
}

int dn_vulkan_probe(DnVulkanProbeResult *out_result) {
    if (!out_result) {
        return -1;
    }
    memset(out_result, 0, sizeof(*out_result));
    snprintf(out_result->device_type, sizeof(out_result->device_type), "%s", "UNKNOWN");

    void *lib = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!lib) {
        snprintf(out_result->error, sizeof(out_result->error), "%s", "libvulkan.so not loadable on this device");
        return 0;
    }
    out_result->loader_present = 1;

    PFN_vkGetInstanceProcAddr gipa = (PFN_vkGetInstanceProcAddr)dlsym(lib, "vkGetInstanceProcAddr");
    if (!gipa) {
        snprintf(out_result->error, sizeof(out_result->error), "%s", "vkGetInstanceProcAddr symbol missing");
        dlclose(lib);
        return 0;
    }

    VkResult vk_res = VK_SUCCESS;
    VkInstance instance = create_minimal_instance(gipa, &vk_res);
    if (instance == VK_NULL_HANDLE) {
        snprintf(out_result->error, sizeof(out_result->error), "vkCreateInstance failed (VkResult=%d)", (int)vk_res);
        dlclose(lib);
        return 0;
    }
    out_result->instance_created = 1;

    PFN_vkDestroyInstance fn_destroy_inst = (PFN_vkDestroyInstance)gipa(instance, "vkDestroyInstance");
    PFN_vkEnumeratePhysicalDevices fn_enum_phys = (PFN_vkEnumeratePhysicalDevices)gipa(instance, "vkEnumeratePhysicalDevices");
    PFN_vkGetPhysicalDeviceProperties fn_get_props = (PFN_vkGetPhysicalDeviceProperties)gipa(instance, "vkGetPhysicalDeviceProperties");
    PFN_vkGetPhysicalDeviceQueueFamilyProperties fn_get_qf =
        (PFN_vkGetPhysicalDeviceQueueFamilyProperties)gipa(instance, "vkGetPhysicalDeviceQueueFamilyProperties");
    PFN_vkEnumerateDeviceExtensionProperties fn_enum_ext =
        (PFN_vkEnumerateDeviceExtensionProperties)gipa(instance, "vkEnumerateDeviceExtensionProperties");

    if (!fn_enum_phys || !fn_get_props || !fn_get_qf) {
        snprintf(out_result->error, sizeof(out_result->error), "%s", "Core Vulkan physical-device functions missing");
        if (fn_destroy_inst) fn_destroy_inst(instance, NULL);
        dlclose(lib);
        return 0;
    }

    VkPhysicalDevice phys = VK_NULL_HANDLE;
    VkPhysicalDeviceProperties props;
    uint32_t total_count = 0;
    int has_gfx = 0;
    int has_cmp = 0;
    uint32_t cmp_qf = 0;

    if (select_physical_device(
            instance, fn_enum_phys, fn_get_props, fn_get_qf, 0,
            &phys, &props, &total_count, &has_gfx, &has_cmp, &cmp_qf) != 0) {
        snprintf(out_result->error, sizeof(out_result->error), "%s", "No Vulkan physical devices returned");
        if (fn_destroy_inst) fn_destroy_inst(instance, NULL);
        dlclose(lib);
        return 0;
    }

    out_result->device_count = total_count;
    snprintf(out_result->device_name, sizeof(out_result->device_name), "%s", props.deviceName);
    snprintf(out_result->device_type, sizeof(out_result->device_type), "%s", device_type_label(props.deviceType));
    out_result->vendor_id = props.vendorID;
    out_result->device_id = props.deviceID;
    out_result->api_version_major = VK_VERSION_MAJOR(props.apiVersion);
    out_result->api_version_minor = VK_VERSION_MINOR(props.apiVersion);
    out_result->api_version_patch = VK_VERSION_PATCH(props.apiVersion);
    out_result->driver_version = props.driverVersion;
    out_result->graphics_queue_supported = has_gfx;
    out_result->compute_queue_supported = has_cmp;
    out_result->max_compute_work_group_x = props.limits.maxComputeWorkGroupCount[0];
    out_result->max_push_constants_bytes = props.limits.maxPushConstantsSize;

    if (fn_enum_ext) {
        uint32_t ext_count = 0;
        if (fn_enum_ext(phys, NULL, &ext_count, NULL) == VK_SUCCESS && ext_count > 0) {
            uint32_t cap = ext_count > 12u ? 12u : ext_count;
            VkExtensionProperties exts[12];
            if (fn_enum_ext(phys, NULL, &cap, exts) == VK_SUCCESS) {
                size_t pos = 0;
                for (uint32_t i = 0; i < cap && pos + 2 < sizeof(out_result->extensions_sample); ++i) {
                    int n = snprintf(
                        out_result->extensions_sample + pos,
                        sizeof(out_result->extensions_sample) - pos,
                        "%s%s",
                        (i == 0) ? "" : ",",
                        exts[i].extensionName
                    );
                    if (n <= 0) break;
                    pos += (size_t)n;
                }
            }
        }
    }

    if (fn_destroy_inst) fn_destroy_inst(instance, NULL);
    dlclose(lib);
    return 0;
}

/* Destroys the persistent context if it exists (GPU must be idle). */
void dn_vulkan_context_reset(void) {
    pthread_mutex_lock(&g_ctx_lock);
    if (g_ctx.quarantined) {
        /* Quarantined contexts are deliberately retained (unconfirmed GPU
         * completion). Keep retaining it; only a fresh process can clean up. */
        pthread_mutex_unlock(&g_ctx_lock);
        return;
    }
    if (g_ctx.valid) {
        context_destroy(&g_ctx);
    }
    pthread_mutex_unlock(&g_ctx_lock);
}

int dn_vulkan_exec_vec_transform_i32(
    const uint8_t *spirv_bytes,
    size_t spirv_size,
    const int32_t *in_data,
    int32_t *out_data,
    uint32_t count,
    char *err_buf,
    size_t err_cap
) {
    if (!in_data || !out_data || count == 0 || count > DN_VK_MAX_ELEMENTS) {
        set_vk_err(err_buf, err_cap, "Invalid Vulkan compute input buffer or count");
        return -1;
    }
    if (dn_spirv_validate_compute(spirv_bytes, spirv_size, err_buf, err_cap) != 0) {
        return -2;
    }

    /* Failure/drain state for the per-call cleanup path; initialized here because
     * several early `goto per_call_cleanup` exits occur before the submit/wait
     * section sets them (clang -Wsometimes-uninitialized correctly flags this). */
    int poisoned = 0;
    int quarantine = 0;

    pthread_mutex_lock(&g_ctx_lock);

    if (g_ctx.quarantined) {
        set_vk_err(err_buf, err_cap, "Vulkan context quarantined after unconfirmed GPU completion");
        pthread_mutex_unlock(&g_ctx_lock);
        return -7;
    }

    if (!g_ctx.valid) {
        int init_rc = context_init(&g_ctx, err_buf, err_cap);
        if (init_rc != 0) {
            pthread_mutex_unlock(&g_ctx_lock);
            return init_rc;
        }
    }

    DnVkContext *c = &g_ctx;
    int rc = -3;

    /* The element count is not the workgroup count: divide by the kernel's LocalSize first. */
    const uint32_t local_x = dn_vk_spirv_local_size_x(spirv_bytes, spirv_size);
    uint32_t group_count = 0;
    int grid_rc = dn_vk_compute_dispatch_grid(
        count,
        local_x,
        c->props.limits.maxComputeWorkGroupSize[0],
        c->props.limits.maxComputeWorkGroupCount[0],
        &group_count
    );
    if (grid_rc != 0) {
        char msg[192];
        snprintf(
            msg,
            sizeof(msg),
            "Device Vulkan compute limits insufficient: %u elements at LocalSize %u need %u workgroups "
            "(device max %u workgroups, max LocalSize %u)",
            (unsigned)count,
            (unsigned)local_x,
            (unsigned)((count + (local_x ? local_x : 1u) - 1u) / (local_x ? local_x : 1u)),
            (unsigned)c->props.limits.maxComputeWorkGroupCount[0],
            (unsigned)c->props.limits.maxComputeWorkGroupSize[0]
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -4;
        goto out_unlock;
    }

    VkDeviceSize buf_bytes = (VkDeviceSize)count * sizeof(int32_t);
    if (buffers_ensure(c, buf_bytes, err_buf, err_cap) != 0) {
        rc = -6;
        goto out_unlock;
    }

    int slot = pipeline_for(c, spirv_bytes, spirv_size, err_buf, err_cap);
    if (slot < 0) {
        rc = -5;
        goto out_unlock;
    }
    DnVkPipelineObjects *po = &c->pipe_objs[slot];

    /* Per-call objects (cheap to create, impossible to safely cache across
     * arbitrary dispatch counts): descriptor pool + set, command buffer, fence. */
    VkDescriptorPool dpool = VK_NULL_HANDLE;
    VkDescriptorSet dset = VK_NULL_HANDLE;
    VkCommandBuffer cmd = VK_NULL_HANDLE;
    VkFence fence = VK_NULL_HANDLE;
    int dpool_created = 0;
    int cb_allocated = 0;
    int fence_created = 0;

    VkDescriptorPoolSize dps;
    dps.type = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    dps.descriptorCount = 2;

    VkDescriptorPoolCreateInfo dp_ci;
    memset(&dp_ci, 0, sizeof(dp_ci));
    dp_ci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO;
    dp_ci.maxSets = 1;
    dp_ci.poolSizeCount = 1;
    dp_ci.pPoolSizes = &dps;
    if (c->fn_create_dpool(c->device, &dp_ci, NULL, &dpool) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateDescriptorPool failed");
        rc = -5;
        goto per_call_cleanup;
    }
    dpool_created = 1;

    VkDescriptorSetAllocateInfo ds_ai;
    memset(&ds_ai, 0, sizeof(ds_ai));
    ds_ai.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO;
    ds_ai.descriptorPool = dpool;
    ds_ai.descriptorSetCount = 1;
    ds_ai.pSetLayouts = &po->dsl;
    if (c->fn_alloc_ds(c->device, &ds_ai, &dset) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkAllocateDescriptorSets failed");
        rc = -5;
        goto per_call_cleanup;
    }

    VkDescriptorBufferInfo dbi_in = { c->in_buf, 0, buf_bytes };
    VkDescriptorBufferInfo dbi_out = { c->out_buf, 0, buf_bytes };
    VkWriteDescriptorSet writes[2];
    memset(writes, 0, sizeof(writes));
    writes[0].sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
    writes[0].dstSet = dset;
    writes[0].dstBinding = 0;
    writes[0].descriptorCount = 1;
    writes[0].descriptorType = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    writes[0].pBufferInfo = &dbi_in;
    writes[1].sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
    writes[1].dstSet = dset;
    writes[1].dstBinding = 1;
    writes[1].descriptorCount = 1;
    writes[1].descriptorType = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    writes[1].pBufferInfo = &dbi_out;
    c->fn_update_ds(c->device, 2, writes, 0, NULL);

    VkCommandBufferAllocateInfo cb_ai;
    memset(&cb_ai, 0, sizeof(cb_ai));
    cb_ai.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO;
    cb_ai.commandPool = c->cpool;
    cb_ai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
    cb_ai.commandBufferCount = 1;
    if (c->fn_alloc_cb(c->device, &cb_ai, &cmd) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkAllocateCommandBuffers failed");
        rc = -7;
        goto per_call_cleanup;
    }
    cb_allocated = 1;

    VkCommandBufferBeginInfo cbbi;
    memset(&cbbi, 0, sizeof(cbbi));
    cbbi.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO;
    cbbi.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
    if (c->fn_begin_cb(cmd, &cbbi) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkBeginCommandBuffer failed");
        rc = -7;
        goto per_call_cleanup;
    }
    c->fn_cmd_bind_pipe(cmd, VK_PIPELINE_BIND_POINT_COMPUTE, po->pipeline);
    c->fn_cmd_bind_ds(cmd, VK_PIPELINE_BIND_POINT_COMPUTE, po->pl, 0, 1, &dset, 0, NULL);
    c->fn_cmd_push(cmd, po->pl, VK_SHADER_STAGE_COMPUTE_BIT, 0, sizeof(uint32_t), &count);
    c->fn_cmd_dispatch(cmd, group_count, 1, 1);

    VkMemoryBarrier mb;
    memset(&mb, 0, sizeof(mb));
    mb.sType = VK_STRUCTURE_TYPE_MEMORY_BARRIER;
    mb.srcAccessMask = VK_ACCESS_SHADER_WRITE_BIT;
    mb.dstAccessMask = VK_ACCESS_HOST_READ_BIT;
    c->fn_cmd_barrier(
        cmd,
        VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
        VK_PIPELINE_STAGE_HOST_BIT,
        0, 1, &mb, 0, NULL, 0, NULL
    );
    if (c->fn_end_cb(cmd) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkEndCommandBuffer failed");
        rc = -7;
        goto per_call_cleanup;
    }

    VkFenceCreateInfo fci;
    memset(&fci, 0, sizeof(fci));
    fci.sType = VK_STRUCTURE_TYPE_FENCE_CREATE_INFO;
    if (c->fn_create_fence(c->device, &fci, NULL, &fence) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateFence failed");
        rc = -7;
        goto per_call_cleanup;
    }
    fence_created = 1;

    /* Upload through the persistently mapped pool. */
    memcpy(c->mapped_in, in_data, (size_t)buf_bytes);

    VkSubmitInfo si;
    memset(&si, 0, sizeof(si));
    si.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO;
    si.commandBufferCount = 1;
    si.pCommandBuffers = &cmd;

    if (c->fn_submit(c->queue, 1, &si, fence) != VK_SUCCESS) {
        int drained = c->fn_device_wait_idle(c->device) == VK_SUCCESS;
        char msg[192];
        snprintf(
            msg,
            sizeof(msg),
            "vkQueueSubmit failed%s",
            drained ? "" : "; Vulkan resources retained because GPU completion is unconfirmed"
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -7;
        poisoned = 1;
        quarantine = !drained;
        goto per_call_cleanup;
    }

    VkResult wait_res = c->fn_wait_fences(c->device, 1, &fence, VK_TRUE, DN_VK_FENCE_TIMEOUT_NS);
    if (wait_res != VK_SUCCESS) {
        int drained = c->fn_device_wait_idle(c->device) == VK_SUCCESS;
        char msg[192];
        snprintf(
            msg,
            sizeof(msg),
            "vkWaitForFences failed or timed out (VkResult=%d)%s",
            (int)wait_res,
            drained ? "" : "; Vulkan resources retained because GPU completion is unconfirmed"
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -7;
        poisoned = 1;
        quarantine = !drained;
        goto per_call_cleanup;
    }

    memcpy(out_data, c->mapped_out, (size_t)buf_bytes);

    if (err_buf && err_cap > 0) err_buf[0] = '\0';
    rc = 0;
    c->dispatch_count += 1u;

per_call_cleanup:
    /* Per-call objects are safe to destroy once the device is drained; on the
     * unconfirmed-completion path everything (including them) is retained. */
    if (!quarantine) {
        if (fence_created && fence != VK_NULL_HANDLE) c->fn_destroy_fence(c->device, fence, NULL);
        if (cb_allocated && cmd != VK_NULL_HANDLE) c->fn_free_cb(c->device, c->cpool, 1, &cmd);
        if (dpool_created && dpool != VK_NULL_HANDLE) c->fn_destroy_dpool(c->device, dpool, NULL);
    }

    if (poisoned && !quarantine) {
        /* Confirmed idle: destroy the reusable context; the next dispatch
         * rebuilds it from scratch (transparent recovery, same error code
         * surfaces to the broker so the CPU fallback path stays unchanged). */
        context_destroy(c);
    } else if (poisoned && quarantine) {
        c->valid = 0;
        c->quarantined = 1;
    }

out_unlock:
    pthread_mutex_unlock(&g_ctx_lock);
    return rc;
}

#endif /* __ANDROID__ */
