#!/usr/bin/env python3
"""
Deterministic offline generator for DroidNux's minimal SPIR-V 1.0 compute kernel.

Equivalent GLSL (zero runtime shader compiler / zero shaderc bundled in APK):
  #version 450
  layout(local_size_x = 64, local_size_y = 1, local_size_z = 1) in;
  layout(std430, set = 0, binding = 0) buffer InBuf  { uint data[]; } inBuf;
  layout(std430, set = 0, binding = 1) buffer OutBuf { uint data[]; } outBuf;
  layout(push_constant) uniform Push { uint count; } pc;
  void main() {
      uint idx = gl_GlobalInvocationID.x;
      if (idx < pc.count) {
          outBuf.data[idx] = inBuf.data[idx] * 3u + 7u;
      }
  }

Uses BufferBlock + StorageClass Uniform for unconditional Vulkan 1.0-1.4 compatibility
without requiring VK_KHR_storage_buffer_storage_class.

History (0.5.3-m4): the generator used to declare LocalSize 1, so the dispatcher launched one
workgroup per element and the GPU rejected workloads above maxComputeWorkGroupCount (65535). The
element must be computed once per 64 invocations (LOCAL_SIZE_X) and the dispatcher divides the
element count by exactly that value (see vk_dispatch.c).

Opcode note: OpIMul is 132; 133 is OpFMul (float only). spirv-val in CI rejects an integer result
type on OpFMul, which is how a wrong "fix" of this constant is caught before a build ships.
"""
import struct
from pathlib import Path

# SPIR-V 1.0 header constants
SPIRV_MAGIC = 0x07230203
SPIRV_VERSION_1_0 = 0x00010000
GENERATOR_MAGIC = 0x00000000

# Opcodes
OP_MEMORY_MODEL = 14
OP_ENTRY_POINT = 15
OP_EXECUTION_MODE = 16
OP_CAPABILITY = 17
OP_TYPE_VOID = 19
OP_TYPE_BOOL = 20
OP_TYPE_INT = 21
OP_TYPE_VECTOR = 23
OP_TYPE_RUNTIME_ARRAY = 29
OP_TYPE_STRUCT = 30
OP_TYPE_POINTER = 32
OP_TYPE_FUNCTION = 33
OP_CONSTANT = 43
OP_FUNCTION = 54
OP_FUNCTION_END = 56
OP_VARIABLE = 59
OP_LOAD = 61
OP_STORE = 62
OP_ACCESS_CHAIN = 65
OP_DECORATE = 71
OP_MEMBER_DECORATE = 72
OP_I_ADD = 128
OP_I_SUB = 130
OP_I_MUL = 132
OP_F_MUL = 133
OP_U_LESS_THAN = 176
OP_SELECTION_MERGE = 247
OP_LABEL = 248
OP_BRANCH = 249
OP_BRANCH_CONDITIONAL = 250
OP_RETURN = 253

# Enums
CAP_SHADER = 1
ADDR_LOGICAL = 0
MEM_GLSL450 = 1
EXEC_GL_COMPUTE = 5
MODE_LOCAL_SIZE = 17
STORAGE_INPUT = 1
STORAGE_UNIFORM = 2
STORAGE_PUSH_CONSTANT = 9
DEC_BLOCK = 2
DEC_BUFFER_BLOCK = 3
DEC_ARRAY_STRIDE = 6
DEC_BUILTIN = 11
DEC_BINDING = 33
DEC_DESCRIPTOR_SET = 34
DEC_OFFSET = 35
BUILTIN_GLOBAL_INVOCATION_ID = 28

# One workgroup covers 64 elements. LocalSize 1 (the original value) made the GPU launch one
# workgroup per element, which both exhausted maxComputeWorkGroupCount above 65535 elements and
# made every dispatch latency-bound.
LOCAL_SIZE_X = 64


def inst(opcode: int, *operands: int) -> list[int]:
    word_count = 1 + len(operands)
    return [(word_count << 16) | (opcode & 0xFFFF), *operands]


def pack_string(text: str) -> list[int]:
    raw = text.encode("utf-8") + b"\x00"
    while len(raw) % 4 != 0:
        raw += b"\x00"
    return list(struct.unpack(f"<{len(raw) // 4}I", raw))


def build_module() -> bytes:
    # Stable ID table (1..34)
    main_id = 1
    void_t = 2
    fn_t = 3
    uint_t = 4
    bool_t = 5
    v3uint_t = 6
    ptr_in_v3uint_t = 7
    ptr_in_uint_t = 8
    gid_var = 9
    c0 = 10
    c3 = 11
    c7 = 12
    arr_uint_t = 13
    buf_struct_t = 14
    ptr_uni_buf_t = 15
    ptr_uni_uint_t = 16
    in_buf_var = 17
    out_buf_var = 18
    push_struct_t = 19
    ptr_push_struct_t = 20
    ptr_push_uint_t = 21
    push_var = 22
    entry_lbl = 23
    then_lbl = 24
    end_lbl = 25
    gid_x_ptr = 26
    idx_val = 27
    cnt_ptr = 28
    cnt_val = 29
    cond_val = 30
    src_ptr = 31
    x_val = 32
    mul_val = 33
    res_val = 34
    dst_ptr = 35
    bound = 36

    body: list[int] = []

    # 1. Capabilities
    body += inst(OP_CAPABILITY, CAP_SHADER)

    # 2. Memory model
    body += inst(OP_MEMORY_MODEL, ADDR_LOGICAL, MEM_GLSL450)

    # 3. Entry point & execution mode
    body += inst(OP_ENTRY_POINT, EXEC_GL_COMPUTE, main_id, *pack_string("main"), gid_var)
    # LocalSize must stay in sync with dn_vk_spirv_local_size_x() / dn_vk_compute_dispatch_grid():
    # the dispatcher divides the element count by this value to get the workgroup grid.
    body += inst(OP_EXECUTION_MODE, main_id, MODE_LOCAL_SIZE, LOCAL_SIZE_X, 1, 1)

    # 4. Annotations (Decorations)
    body += inst(OP_DECORATE, gid_var, DEC_BUILTIN, BUILTIN_GLOBAL_INVOCATION_ID)
    body += inst(OP_DECORATE, arr_uint_t, DEC_ARRAY_STRIDE, 4)
    body += inst(OP_MEMBER_DECORATE, buf_struct_t, 0, DEC_OFFSET, 0)
    body += inst(OP_DECORATE, buf_struct_t, DEC_BUFFER_BLOCK)
    body += inst(OP_DECORATE, in_buf_var, DEC_DESCRIPTOR_SET, 0)
    body += inst(OP_DECORATE, in_buf_var, DEC_BINDING, 0)
    body += inst(OP_DECORATE, out_buf_var, DEC_DESCRIPTOR_SET, 0)
    body += inst(OP_DECORATE, out_buf_var, DEC_BINDING, 1)
    body += inst(OP_MEMBER_DECORATE, push_struct_t, 0, DEC_OFFSET, 0)
    body += inst(OP_DECORATE, push_struct_t, DEC_BLOCK)

    # 5. Types, constants, global variables
    body += inst(OP_TYPE_VOID, void_t)
    body += inst(OP_TYPE_FUNCTION, fn_t, void_t)
    body += inst(OP_TYPE_INT, uint_t, 32, 0)
    body += inst(OP_TYPE_BOOL, bool_t)
    body += inst(OP_TYPE_VECTOR, v3uint_t, uint_t, 3)
    body += inst(OP_TYPE_POINTER, ptr_in_v3uint_t, STORAGE_INPUT, v3uint_t)
    body += inst(OP_TYPE_POINTER, ptr_in_uint_t, STORAGE_INPUT, uint_t)
    body += inst(OP_VARIABLE, ptr_in_v3uint_t, gid_var, STORAGE_INPUT)
    body += inst(OP_CONSTANT, uint_t, c0, 0)
    body += inst(OP_CONSTANT, uint_t, c3, 3)
    body += inst(OP_CONSTANT, uint_t, c7, 7)
    body += inst(OP_TYPE_RUNTIME_ARRAY, arr_uint_t, uint_t)
    body += inst(OP_TYPE_STRUCT, buf_struct_t, arr_uint_t)
    body += inst(OP_TYPE_POINTER, ptr_uni_buf_t, STORAGE_UNIFORM, buf_struct_t)
    body += inst(OP_TYPE_POINTER, ptr_uni_uint_t, STORAGE_UNIFORM, uint_t)
    body += inst(OP_VARIABLE, ptr_uni_buf_t, in_buf_var, STORAGE_UNIFORM)
    body += inst(OP_VARIABLE, ptr_uni_buf_t, out_buf_var, STORAGE_UNIFORM)
    body += inst(OP_TYPE_STRUCT, push_struct_t, uint_t)
    body += inst(OP_TYPE_POINTER, ptr_push_struct_t, STORAGE_PUSH_CONSTANT, push_struct_t)
    body += inst(OP_TYPE_POINTER, ptr_push_uint_t, STORAGE_PUSH_CONSTANT, uint_t)
    body += inst(OP_VARIABLE, ptr_push_struct_t, push_var, STORAGE_PUSH_CONSTANT)

    # 6. Function body
    body += inst(OP_FUNCTION, void_t, main_id, 0, fn_t)
    body += inst(OP_LABEL, entry_lbl)
    body += inst(OP_ACCESS_CHAIN, ptr_in_uint_t, gid_x_ptr, gid_var, c0)
    body += inst(OP_LOAD, uint_t, idx_val, gid_x_ptr)
    body += inst(OP_ACCESS_CHAIN, ptr_push_uint_t, cnt_ptr, push_var, c0)
    body += inst(OP_LOAD, uint_t, cnt_val, cnt_ptr)
    body += inst(OP_U_LESS_THAN, bool_t, cond_val, idx_val, cnt_val)
    body += inst(OP_SELECTION_MERGE, end_lbl, 0)
    body += inst(OP_BRANCH_CONDITIONAL, cond_val, then_lbl, end_lbl)

    body += inst(OP_LABEL, then_lbl)
    body += inst(OP_ACCESS_CHAIN, ptr_uni_uint_t, src_ptr, in_buf_var, c0, idx_val)
    body += inst(OP_LOAD, uint_t, x_val, src_ptr)
    body += inst(OP_I_MUL, uint_t, mul_val, x_val, c3)
    body += inst(OP_I_ADD, uint_t, res_val, mul_val, c7)
    body += inst(OP_ACCESS_CHAIN, ptr_uni_uint_t, dst_ptr, out_buf_var, c0, idx_val)
    body += inst(OP_STORE, dst_ptr, res_val)
    body += inst(OP_BRANCH, end_lbl)

    body += inst(OP_LABEL, end_lbl)
    body += inst(OP_RETURN)
    body += inst(OP_FUNCTION_END)

    header = [SPIRV_MAGIC, SPIRV_VERSION_1_0, GENERATOR_MAGIC, bound, 0]
    words = header + body
    return struct.pack(f"<{len(words)}I", *words)


def main() -> None:
    out_path = Path("app/src/main/assets/kernels/vec_transform_i32.spv")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    blob = build_module()
    out_path.write_bytes(blob)
    print(f"Generated {out_path} ({len(blob)} bytes, {len(blob) // 4} words)")


if __name__ == "__main__":
    main()
