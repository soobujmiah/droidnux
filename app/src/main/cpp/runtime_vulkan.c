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

#else

#define VK_NO_PROTOTYPES 1
#include <dlfcn.h>
#include <vulkan/vulkan.h>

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

    int rc = -3;
    int cleanup_safe = 1;
    void *lib = NULL;
    VkInstance instance = VK_NULL_HANDLE;
    VkDevice device = VK_NULL_HANDLE;
    VkBuffer in_buf = VK_NULL_HANDLE;
    VkBuffer out_buf = VK_NULL_HANDLE;
    VkDeviceMemory in_mem = VK_NULL_HANDLE;
    VkDeviceMemory out_mem = VK_NULL_HANDLE;
    VkDescriptorSetLayout dsl = VK_NULL_HANDLE;
    VkPipelineLayout pl = VK_NULL_HANDLE;
    VkShaderModule shader = VK_NULL_HANDLE;
    VkPipeline pipeline = VK_NULL_HANDLE;
    VkDescriptorPool dpool = VK_NULL_HANDLE;
    VkCommandPool cpool = VK_NULL_HANDLE;
    VkFence fence = VK_NULL_HANDLE;

    PFN_vkDestroyInstance fn_destroy_inst = NULL;
    PFN_vkDestroyDevice fn_destroy_dev = NULL;
    PFN_vkDestroyBuffer fn_destroy_buf = NULL;
    PFN_vkFreeMemory fn_free_mem = NULL;
    PFN_vkDestroyDescriptorSetLayout fn_destroy_dsl = NULL;
    PFN_vkDestroyPipelineLayout fn_destroy_pl = NULL;
    PFN_vkDestroyShaderModule fn_destroy_shader = NULL;
    PFN_vkDestroyPipeline fn_destroy_pipe = NULL;
    PFN_vkDestroyDescriptorPool fn_destroy_dpool = NULL;
    PFN_vkDestroyCommandPool fn_destroy_cpool = NULL;
    PFN_vkDestroyFence fn_destroy_fence = NULL;
    PFN_vkDeviceWaitIdle fn_device_wait_idle = NULL;

    lib = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!lib) {
        set_vk_err(err_buf, err_cap, "libvulkan.so unavailable");
        return -3;
    }
    PFN_vkGetInstanceProcAddr gipa = (PFN_vkGetInstanceProcAddr)dlsym(lib, "vkGetInstanceProcAddr");
    if (!gipa) {
        set_vk_err(err_buf, err_cap, "vkGetInstanceProcAddr missing");
        goto cleanup;
    }

    VkResult vk_res = VK_SUCCESS;
    instance = create_minimal_instance(gipa, &vk_res);
    if (instance == VK_NULL_HANDLE) {
        char msg[128];
        snprintf(msg, sizeof(msg), "vkCreateInstance failed (%d)", (int)vk_res);
        set_vk_err(err_buf, err_cap, msg);
        goto cleanup;
    }

    fn_destroy_inst = (PFN_vkDestroyInstance)gipa(instance, "vkDestroyInstance");
    PFN_vkEnumeratePhysicalDevices fn_enum_phys = (PFN_vkEnumeratePhysicalDevices)gipa(instance, "vkEnumeratePhysicalDevices");
    PFN_vkGetPhysicalDeviceProperties fn_get_props = (PFN_vkGetPhysicalDeviceProperties)gipa(instance, "vkGetPhysicalDeviceProperties");
    PFN_vkGetPhysicalDeviceQueueFamilyProperties fn_get_qf =
        (PFN_vkGetPhysicalDeviceQueueFamilyProperties)gipa(instance, "vkGetPhysicalDeviceQueueFamilyProperties");
    PFN_vkGetPhysicalDeviceMemoryProperties fn_get_mem =
        (PFN_vkGetPhysicalDeviceMemoryProperties)gipa(instance, "vkGetPhysicalDeviceMemoryProperties");
    PFN_vkCreateDevice fn_create_dev = (PFN_vkCreateDevice)gipa(instance, "vkCreateDevice");
    PFN_vkGetDeviceProcAddr gdpa = (PFN_vkGetDeviceProcAddr)gipa(instance, "vkGetDeviceProcAddr");

    if (!fn_enum_phys || !fn_get_props || !fn_get_qf || !fn_get_mem || !fn_create_dev || !gdpa) {
        set_vk_err(err_buf, err_cap, "Required Vulkan instance functions missing");
        goto cleanup;
    }

    VkPhysicalDevice phys = VK_NULL_HANDLE;
    VkPhysicalDeviceProperties props;
    uint32_t total_count = 0;
    int has_gfx = 0;
    int has_cmp = 0;
    uint32_t cmp_qf = 0;
    if (select_physical_device(
            instance, fn_enum_phys, fn_get_props, fn_get_qf, 1,
            &phys, &props, &total_count, &has_gfx, &has_cmp, &cmp_qf) != 0) {
        set_vk_err(err_buf, err_cap, "No Vulkan physical device exposes VK_QUEUE_COMPUTE_BIT");
        rc = -4;
        goto cleanup;
    }
    if (props.limits.maxPushConstantsSize < 4u) {
        set_vk_err(err_buf, err_cap, "Device Vulkan push-constant limit insufficient for workload");
        rc = -4;
        goto cleanup;
    }

    /* The element count is not the workgroup count: divide by the kernel's LocalSize first. */
    const uint32_t local_x = dn_vk_spirv_local_size_x(spirv_bytes, spirv_size);
    uint32_t group_count = 0;
    int grid_rc = dn_vk_compute_dispatch_grid(
        count,
        local_x,
        props.limits.maxComputeWorkGroupSize[0],
        props.limits.maxComputeWorkGroupCount[0],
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
            (unsigned)props.limits.maxComputeWorkGroupCount[0],
            (unsigned)props.limits.maxComputeWorkGroupSize[0]
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -4;
        goto cleanup;
    }

    float q_prio = 1.0f;
    VkDeviceQueueCreateInfo qci;
    memset(&qci, 0, sizeof(qci));
    qci.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
    qci.queueFamilyIndex = cmp_qf;
    qci.queueCount = 1;
    qci.pQueuePriorities = &q_prio;

    VkDeviceCreateInfo dci;
    memset(&dci, 0, sizeof(dci));
    dci.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
    dci.queueCreateInfoCount = 1;
    dci.pQueueCreateInfos = &qci;

    if (fn_create_dev(phys, &dci, NULL, &device) != VK_SUCCESS || device == VK_NULL_HANDLE) {
        set_vk_err(err_buf, err_cap, "vkCreateDevice failed");
        rc = -5;
        goto cleanup;
    }

    fn_destroy_dev = (PFN_vkDestroyDevice)gdpa(device, "vkDestroyDevice");
    PFN_vkGetDeviceQueue fn_get_queue = (PFN_vkGetDeviceQueue)gdpa(device, "vkGetDeviceQueue");
    PFN_vkCreateBuffer fn_create_buf = (PFN_vkCreateBuffer)gdpa(device, "vkCreateBuffer");
    fn_destroy_buf = (PFN_vkDestroyBuffer)gdpa(device, "vkDestroyBuffer");
    PFN_vkGetBufferMemoryRequirements fn_buf_reqs = (PFN_vkGetBufferMemoryRequirements)gdpa(device, "vkGetBufferMemoryRequirements");
    PFN_vkAllocateMemory fn_alloc_mem = (PFN_vkAllocateMemory)gdpa(device, "vkAllocateMemory");
    fn_free_mem = (PFN_vkFreeMemory)gdpa(device, "vkFreeMemory");
    PFN_vkBindBufferMemory fn_bind_mem = (PFN_vkBindBufferMemory)gdpa(device, "vkBindBufferMemory");
    PFN_vkMapMemory fn_map_mem = (PFN_vkMapMemory)gdpa(device, "vkMapMemory");
    PFN_vkUnmapMemory fn_unmap_mem = (PFN_vkUnmapMemory)gdpa(device, "vkUnmapMemory");
    PFN_vkCreateDescriptorSetLayout fn_create_dsl = (PFN_vkCreateDescriptorSetLayout)gdpa(device, "vkCreateDescriptorSetLayout");
    fn_destroy_dsl = (PFN_vkDestroyDescriptorSetLayout)gdpa(device, "vkDestroyDescriptorSetLayout");
    PFN_vkCreatePipelineLayout fn_create_pl = (PFN_vkCreatePipelineLayout)gdpa(device, "vkCreatePipelineLayout");
    fn_destroy_pl = (PFN_vkDestroyPipelineLayout)gdpa(device, "vkDestroyPipelineLayout");
    PFN_vkCreateShaderModule fn_create_shader = (PFN_vkCreateShaderModule)gdpa(device, "vkCreateShaderModule");
    fn_destroy_shader = (PFN_vkDestroyShaderModule)gdpa(device, "vkDestroyShaderModule");
    PFN_vkCreateComputePipelines fn_create_pipes = (PFN_vkCreateComputePipelines)gdpa(device, "vkCreateComputePipelines");
    fn_destroy_pipe = (PFN_vkDestroyPipeline)gdpa(device, "vkDestroyPipeline");
    PFN_vkCreateDescriptorPool fn_create_dpool = (PFN_vkCreateDescriptorPool)gdpa(device, "vkCreateDescriptorPool");
    fn_destroy_dpool = (PFN_vkDestroyDescriptorPool)gdpa(device, "vkDestroyDescriptorPool");
    PFN_vkAllocateDescriptorSets fn_alloc_ds = (PFN_vkAllocateDescriptorSets)gdpa(device, "vkAllocateDescriptorSets");
    PFN_vkUpdateDescriptorSets fn_update_ds = (PFN_vkUpdateDescriptorSets)gdpa(device, "vkUpdateDescriptorSets");
    PFN_vkCreateCommandPool fn_create_cpool = (PFN_vkCreateCommandPool)gdpa(device, "vkCreateCommandPool");
    fn_destroy_cpool = (PFN_vkDestroyCommandPool)gdpa(device, "vkDestroyCommandPool");
    PFN_vkAllocateCommandBuffers fn_alloc_cb = (PFN_vkAllocateCommandBuffers)gdpa(device, "vkAllocateCommandBuffers");
    PFN_vkBeginCommandBuffer fn_begin_cb = (PFN_vkBeginCommandBuffer)gdpa(device, "vkBeginCommandBuffer");
    PFN_vkEndCommandBuffer fn_end_cb = (PFN_vkEndCommandBuffer)gdpa(device, "vkEndCommandBuffer");
    PFN_vkCmdBindPipeline fn_cmd_bind_pipe = (PFN_vkCmdBindPipeline)gdpa(device, "vkCmdBindPipeline");
    PFN_vkCmdBindDescriptorSets fn_cmd_bind_ds = (PFN_vkCmdBindDescriptorSets)gdpa(device, "vkCmdBindDescriptorSets");
    PFN_vkCmdPushConstants fn_cmd_push = (PFN_vkCmdPushConstants)gdpa(device, "vkCmdPushConstants");
    PFN_vkCmdDispatch fn_cmd_dispatch = (PFN_vkCmdDispatch)gdpa(device, "vkCmdDispatch");
    PFN_vkCmdPipelineBarrier fn_cmd_barrier = (PFN_vkCmdPipelineBarrier)gdpa(device, "vkCmdPipelineBarrier");
    PFN_vkCreateFence fn_create_fence = (PFN_vkCreateFence)gdpa(device, "vkCreateFence");
    fn_destroy_fence = (PFN_vkDestroyFence)gdpa(device, "vkDestroyFence");
    PFN_vkQueueSubmit fn_submit = (PFN_vkQueueSubmit)gdpa(device, "vkQueueSubmit");
    PFN_vkWaitForFences fn_wait_fences = (PFN_vkWaitForFences)gdpa(device, "vkWaitForFences");
    fn_device_wait_idle = (PFN_vkDeviceWaitIdle)gdpa(device, "vkDeviceWaitIdle");

    if (!fn_get_queue || !fn_create_buf || !fn_buf_reqs || !fn_alloc_mem || !fn_bind_mem ||
        !fn_map_mem || !fn_unmap_mem || !fn_create_dsl || !fn_create_pl || !fn_create_shader ||
        !fn_create_pipes || !fn_create_dpool || !fn_alloc_ds || !fn_update_ds ||
        !fn_create_cpool || !fn_alloc_cb || !fn_begin_cb || !fn_end_cb ||
        !fn_cmd_bind_pipe || !fn_cmd_bind_ds || !fn_cmd_push || !fn_cmd_dispatch ||
        !fn_cmd_barrier || !fn_create_fence || !fn_submit || !fn_wait_fences) {
        set_vk_err(err_buf, err_cap, "Required Vulkan device compute functions missing");
        rc = -5;
        goto cleanup;
    }

    VkQueue queue = VK_NULL_HANDLE;
    fn_get_queue(device, cmp_qf, 0, &queue);

    VkDeviceSize buf_bytes = (VkDeviceSize)count * sizeof(int32_t);
    VkBufferCreateInfo bci;
    memset(&bci, 0, sizeof(bci));
    bci.sType = VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO;
    bci.size = buf_bytes;
    bci.usage = VK_BUFFER_USAGE_STORAGE_BUFFER_BIT;
    bci.sharingMode = VK_SHARING_MODE_EXCLUSIVE;

    if (fn_create_buf(device, &bci, NULL, &in_buf) != VK_SUCCESS ||
        fn_create_buf(device, &bci, NULL, &out_buf) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateBuffer failed");
        rc = -6;
        goto cleanup;
    }

    VkPhysicalDeviceMemoryProperties mem_props;
    fn_get_mem(phys, &mem_props);

    VkMemoryRequirements in_req, out_req;
    fn_buf_reqs(device, in_buf, &in_req);
    fn_buf_reqs(device, out_buf, &out_req);

    VkMemoryPropertyFlags host_flags = VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT;
    uint32_t in_type = find_memory_type(&mem_props, in_req.memoryTypeBits, host_flags);
    uint32_t out_type = find_memory_type(&mem_props, out_req.memoryTypeBits, host_flags);
    if (in_type == UINT32_MAX || out_type == UINT32_MAX) {
        set_vk_err(err_buf, err_cap, "No HOST_VISIBLE|HOST_COHERENT Vulkan memory type found");
        rc = -6;
        goto cleanup;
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

    if (fn_alloc_mem(device, &mai_in, NULL, &in_mem) != VK_SUCCESS ||
        fn_alloc_mem(device, &mai_out, NULL, &out_mem) != VK_SUCCESS ||
        fn_bind_mem(device, in_buf, in_mem, 0) != VK_SUCCESS ||
        fn_bind_mem(device, out_buf, out_mem, 0) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "Vulkan memory allocation or bind failed");
        rc = -6;
        goto cleanup;
    }

    void *mapped_in = NULL;
    if (fn_map_mem(device, in_mem, 0, buf_bytes, 0, &mapped_in) != VK_SUCCESS || !mapped_in) {
        set_vk_err(err_buf, err_cap, "vkMapMemory (input) failed");
        rc = -6;
        goto cleanup;
    }
    memcpy(mapped_in, in_data, (size_t)buf_bytes);
    fn_unmap_mem(device, in_mem);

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
    if (fn_create_dsl(device, &dsl_ci, NULL, &dsl) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateDescriptorSetLayout failed");
        rc = -5;
        goto cleanup;
    }

    VkPushConstantRange pcr;
    pcr.stageFlags = VK_SHADER_STAGE_COMPUTE_BIT;
    pcr.offset = 0;
    pcr.size = sizeof(uint32_t);

    VkPipelineLayoutCreateInfo pl_ci;
    memset(&pl_ci, 0, sizeof(pl_ci));
    pl_ci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
    pl_ci.setLayoutCount = 1;
    pl_ci.pSetLayouts = &dsl;
    pl_ci.pushConstantRangeCount = 1;
    pl_ci.pPushConstantRanges = &pcr;
    if (fn_create_pl(device, &pl_ci, NULL, &pl) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreatePipelineLayout failed");
        rc = -5;
        goto cleanup;
    }

    /* Copy SPIR-V into aligned uint32_t buffer before vkCreateShaderModule. */
    uint32_t *aligned_code = (uint32_t *)malloc(spirv_size);
    if (!aligned_code) {
        set_vk_err(err_buf, err_cap, "Out of memory copying SPIR-V module");
        rc = -6;
        goto cleanup;
    }
    memcpy(aligned_code, spirv_bytes, spirv_size);

    VkShaderModuleCreateInfo sm_ci;
    memset(&sm_ci, 0, sizeof(sm_ci));
    sm_ci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
    sm_ci.codeSize = spirv_size;
    sm_ci.pCode = aligned_code;
    VkResult sm_res = fn_create_shader(device, &sm_ci, NULL, &shader);
    free(aligned_code);
    if (sm_res != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateShaderModule rejected SPIR-V");
        rc = -5;
        goto cleanup;
    }

    VkComputePipelineCreateInfo cp_ci;
    memset(&cp_ci, 0, sizeof(cp_ci));
    cp_ci.sType = VK_STRUCTURE_TYPE_COMPUTE_PIPELINE_CREATE_INFO;
    cp_ci.stage.sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
    cp_ci.stage.stage = VK_SHADER_STAGE_COMPUTE_BIT;
    cp_ci.stage.module = shader;
    cp_ci.stage.pName = "main";
    cp_ci.layout = pl;
    if (fn_create_pipes(device, VK_NULL_HANDLE, 1, &cp_ci, NULL, &pipeline) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateComputePipelines failed");
        rc = -5;
        goto cleanup;
    }

    VkDescriptorPoolSize dps;
    dps.type = VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
    dps.descriptorCount = 2;

    VkDescriptorPoolCreateInfo dp_ci;
    memset(&dp_ci, 0, sizeof(dp_ci));
    dp_ci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO;
    dp_ci.maxSets = 1;
    dp_ci.poolSizeCount = 1;
    dp_ci.pPoolSizes = &dps;
    if (fn_create_dpool(device, &dp_ci, NULL, &dpool) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateDescriptorPool failed");
        rc = -5;
        goto cleanup;
    }

    VkDescriptorSetAllocateInfo ds_ai;
    memset(&ds_ai, 0, sizeof(ds_ai));
    ds_ai.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO;
    ds_ai.descriptorPool = dpool;
    ds_ai.descriptorSetCount = 1;
    ds_ai.pSetLayouts = &dsl;
    VkDescriptorSet dset = VK_NULL_HANDLE;
    if (fn_alloc_ds(device, &ds_ai, &dset) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkAllocateDescriptorSets failed");
        rc = -5;
        goto cleanup;
    }

    VkDescriptorBufferInfo dbi_in = { in_buf, 0, buf_bytes };
    VkDescriptorBufferInfo dbi_out = { out_buf, 0, buf_bytes };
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
    fn_update_ds(device, 2, writes, 0, NULL);

    VkCommandPoolCreateInfo cp_pool_ci;
    memset(&cp_pool_ci, 0, sizeof(cp_pool_ci));
    cp_pool_ci.sType = VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO;
    cp_pool_ci.queueFamilyIndex = cmp_qf;
    if (fn_create_cpool(device, &cp_pool_ci, NULL, &cpool) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateCommandPool failed");
        rc = -7;
        goto cleanup;
    }

    VkCommandBufferAllocateInfo cb_ai;
    memset(&cb_ai, 0, sizeof(cb_ai));
    cb_ai.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO;
    cb_ai.commandPool = cpool;
    cb_ai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
    cb_ai.commandBufferCount = 1;
    VkCommandBuffer cmd = VK_NULL_HANDLE;
    if (fn_alloc_cb(device, &cb_ai, &cmd) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkAllocateCommandBuffers failed");
        rc = -7;
        goto cleanup;
    }

    VkCommandBufferBeginInfo cbbi;
    memset(&cbbi, 0, sizeof(cbbi));
    cbbi.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO;
    cbbi.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
    if (fn_begin_cb(cmd, &cbbi) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkBeginCommandBuffer failed");
        rc = -7;
        goto cleanup;
    }
    fn_cmd_bind_pipe(cmd, VK_PIPELINE_BIND_POINT_COMPUTE, pipeline);
    fn_cmd_bind_ds(cmd, VK_PIPELINE_BIND_POINT_COMPUTE, pl, 0, 1, &dset, 0, NULL);
    fn_cmd_push(cmd, pl, VK_SHADER_STAGE_COMPUTE_BIT, 0, sizeof(uint32_t), &count);
    fn_cmd_dispatch(cmd, group_count, 1, 1);

    VkMemoryBarrier mb;
    memset(&mb, 0, sizeof(mb));
    mb.sType = VK_STRUCTURE_TYPE_MEMORY_BARRIER;
    mb.srcAccessMask = VK_ACCESS_SHADER_WRITE_BIT;
    mb.dstAccessMask = VK_ACCESS_HOST_READ_BIT;
    fn_cmd_barrier(
        cmd,
        VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
        VK_PIPELINE_STAGE_HOST_BIT,
        0, 1, &mb, 0, NULL, 0, NULL
    );
    if (fn_end_cb(cmd) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkEndCommandBuffer failed");
        rc = -7;
        goto cleanup;
    }

    VkFenceCreateInfo fci;
    memset(&fci, 0, sizeof(fci));
    fci.sType = VK_STRUCTURE_TYPE_FENCE_CREATE_INFO;
    if (fn_create_fence(device, &fci, NULL, &fence) != VK_SUCCESS) {
        set_vk_err(err_buf, err_cap, "vkCreateFence failed");
        rc = -7;
        goto cleanup;
    }

    VkSubmitInfo si;
    memset(&si, 0, sizeof(si));
    si.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO;
    si.commandBufferCount = 1;
    si.pCommandBuffers = &cmd;
    if (fn_submit(queue, 1, &si, fence) != VK_SUCCESS) {
        // Be conservative even on a submit error: if the driver did accept work, destroying the
        // device now could race that work. A successful device-idle drain makes cleanup safe.
        cleanup_safe = fn_device_wait_idle && fn_device_wait_idle(device) == VK_SUCCESS;
        char msg[192];
        snprintf(
            msg,
            sizeof(msg),
            "vkQueueSubmit failed%s",
            cleanup_safe ? "" : "; Vulkan resources retained because GPU completion is unconfirmed"
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -7;
        goto cleanup;
    }

    VkResult wait_res = fn_wait_fences(device, 1, &fence, VK_TRUE, DN_VK_FENCE_TIMEOUT_NS);
    if (wait_res != VK_SUCCESS) {
        // A timeout/error does not prove that the submission finished. Drain the device when
        // possible; otherwise retain every Vulkan object and the library instead of destroying
        // resources that the GPU may still be executing.
        cleanup_safe = fn_device_wait_idle && fn_device_wait_idle(device) == VK_SUCCESS;
        char msg[192];
        snprintf(
            msg,
            sizeof(msg),
            "vkWaitForFences failed or timed out (VkResult=%d)%s",
            (int)wait_res,
            cleanup_safe ? "" : "; Vulkan resources retained because GPU completion is unconfirmed"
        );
        set_vk_err(err_buf, err_cap, msg);
        rc = -7;
        goto cleanup;
    }

    void *mapped_out = NULL;
    if (fn_map_mem(device, out_mem, 0, buf_bytes, 0, &mapped_out) != VK_SUCCESS || !mapped_out) {
        set_vk_err(err_buf, err_cap, "vkMapMemory (output) failed");
        rc = -6;
        goto cleanup;
    }
    memcpy(out_data, mapped_out, (size_t)buf_bytes);
    fn_unmap_mem(device, out_mem);

    if (err_buf && err_cap > 0) err_buf[0] = '\0';
    rc = 0;

cleanup:
    if (!cleanup_safe) {
        // Deliberate leak-on-uncertain-cleanup: destroying the device, command pool, buffers,
        // memory, fence, or loaded Vulkan library while submission may be active is unsafe.
        return rc;
    }
    if (fence != VK_NULL_HANDLE && fn_destroy_fence) fn_destroy_fence(device, fence, NULL);
    if (cpool != VK_NULL_HANDLE && fn_destroy_cpool) fn_destroy_cpool(device, cpool, NULL);
    if (dpool != VK_NULL_HANDLE && fn_destroy_dpool) fn_destroy_dpool(device, dpool, NULL);
    if (pipeline != VK_NULL_HANDLE && fn_destroy_pipe) fn_destroy_pipe(device, pipeline, NULL);
    if (shader != VK_NULL_HANDLE && fn_destroy_shader) fn_destroy_shader(device, shader, NULL);
    if (pl != VK_NULL_HANDLE && fn_destroy_pl) fn_destroy_pl(device, pl, NULL);
    if (dsl != VK_NULL_HANDLE && fn_destroy_dsl) fn_destroy_dsl(device, dsl, NULL);
    if (out_buf != VK_NULL_HANDLE && fn_destroy_buf) fn_destroy_buf(device, out_buf, NULL);
    if (in_buf != VK_NULL_HANDLE && fn_destroy_buf) fn_destroy_buf(device, in_buf, NULL);
    if (out_mem != VK_NULL_HANDLE && fn_free_mem) fn_free_mem(device, out_mem, NULL);
    if (in_mem != VK_NULL_HANDLE && fn_free_mem) fn_free_mem(device, in_mem, NULL);
    if (device != VK_NULL_HANDLE && fn_destroy_dev) fn_destroy_dev(device, NULL);
    if (instance != VK_NULL_HANDLE && fn_destroy_inst) fn_destroy_inst(instance, NULL);
    if (lib) dlclose(lib);
    return rc;
}

#endif /* __ANDROID__ */
