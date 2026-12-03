#ifndef SEEDLESS_RA_ROM_HASH_H
#define SEEDLESS_RA_ROM_HASH_H

#include <stddef.h>
#include <stdint.h>

int seedless_ra_hash_ds_rom(char hash[33], const uint8_t *data, size_t size);

#endif
