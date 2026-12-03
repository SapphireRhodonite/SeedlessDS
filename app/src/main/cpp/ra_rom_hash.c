#include "ra_rom_hash.h"

#include <stdio.h>
#include <string.h>
#include "rc_consoles.h"
#include "rc_hash.h"

enum { DS_HEADER_SIZE = 512, DS_MAX_ARM_CODE = 16 * 1024 * 1024 };

typedef struct {
    const uint8_t *data;
    size_t size;
    size_t offset;
} ra_rom_view_t;

static _Thread_local ra_rom_view_t *active_view;

static uint32_t read_le32(const uint8_t *data) {
    return (uint32_t)data[0] | ((uint32_t)data[1] << 8) |
        ((uint32_t)data[2] << 16) | ((uint32_t)data[3] << 24);
}

static int has_arm_code(const uint8_t *data, size_t size) {
    if (size < DS_HEADER_SIZE) return 0;
    if (read_le32(data) == 0xea00002e && read_le32(data + 0xb0) == 0x00964644) {
        data += DS_HEADER_SIZE;
        size -= DS_HEADER_SIZE;
        if (size < DS_HEADER_SIZE) return 0;
    }

    uint32_t arm9_offset = read_le32(data + 0x20);
    uint32_t arm9_size = read_le32(data + 0x2c);
    uint32_t arm7_offset = read_le32(data + 0x30);
    uint32_t arm7_size = read_le32(data + 0x3c);
    return (uint64_t)arm9_size + arm7_size <= DS_MAX_ARM_CODE &&
        (uint64_t)arm9_offset + arm9_size <= size &&
        (uint64_t)arm7_offset + arm7_size <= size;
}

static void *open_view(const char *path) {
    (void)path;
    return active_view;
}

static void seek_view(void *handle, int64_t offset, int origin) {
    ra_rom_view_t *view = handle;
    if (origin == SEEK_SET && offset >= 0)
        view->offset = (uint64_t)offset < view->size ? (size_t)offset : view->size;
}

static size_t read_view(void *handle, void *buffer, size_t length) {
    ra_rom_view_t *view = handle;
    size_t remaining = view->size - view->offset;
    if (length > remaining) length = remaining;
    memcpy(buffer, view->data + view->offset, length);
    view->offset += length;
    return length;
}

int seedless_ra_hash_ds_rom(char hash[33], const uint8_t *data, size_t size) {
    if (data == NULL || !has_arm_code(data, size)) return 0;

    ra_rom_view_t view = { .data = data, .size = size };
    rc_hash_iterator_t iterator = {
        .path = "cart.nds",
        .callbacks.filereader = {
            .open = open_view,
            .seek = seek_view,
            .read = read_view,
        },
    };
    active_view = &view;
    int ok = rc_hash_generate(hash, RC_CONSOLE_NINTENDO_DS, &iterator);
    active_view = NULL;
    return ok;
}
