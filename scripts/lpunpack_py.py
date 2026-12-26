#!/usr/bin/env python3
"""Minimal Android LP (super) dynamic partition inspector and extractor."""
import os
import struct
import sys

LP_GEOMETRY_MAGIC = 0x616C4467
LP_METADATA_MAGIC = 0x414C5030
LP_SECTOR_SIZE = 512
LP_PARTITION_RESERVED_BYTES = 4096

def parse_super(path, base_offset=0):
    with open(path, "rb") as f:
        # Geometry is at offset 4096
        f.seek(base_offset + LP_PARTITION_RESERVED_BYTES)
        geom = f.read(52)
        magic, struct_size = struct.unpack_from("<II", geom, 0)
        if magic != LP_GEOMETRY_MAGIC:
            raise ValueError(f"Bad geometry magic: {magic:#x}")
        metadata_max_size, metadata_slot_count, logical_block_size = struct.unpack_from("<III", geom, 40)
        print(f"LP geometry: max_meta={metadata_max_size}, slots={metadata_slot_count}, block={logical_block_size}")

        meta_off = base_offset + LP_PARTITION_RESERVED_BYTES + 4096 * 2  # primary slot 0
        f.seek(meta_off)
        hdr = f.read(256)
        m_magic, major, minor, hdr_size = struct.unpack_from("<IHHI", hdr, 0)
        if m_magic != LP_METADATA_MAGIC:
            raise ValueError(f"Bad metadata magic: {m_magic:#x}")
        print(f"LP metadata v{major}.{minor}, header_size={hdr_size}")

        # Table descriptors start at offset 80 in LpMetadataHeader:
        # partitions, extents, groups, block_devices
        tables_off = 80
        if major >= 1 and minor >= 2:
            # 12+32+4+32 = 80
            pass
        part_off, part_num, part_esz = struct.unpack_from("<III", hdr, tables_off + 0)
        ext_off, ext_num, ext_esz = struct.unpack_from("<III", hdr, tables_off + 12)
        grp_off, grp_num, grp_esz = struct.unpack_from("<III", hdr, tables_off + 24)
        bd_off, bd_num, bd_esz = struct.unpack_from("<III", hdr, tables_off + 36)
        print(f"tables: parts={part_num}(sz={part_esz}) exts={ext_num}(sz={ext_esz}) grps={grp_num} bds={bd_num}")

        # Read full tables region
        f.seek(meta_off + hdr_size)
        table_size = max(part_off + part_num * part_esz, ext_off + ext_num * ext_esz,
                         grp_off + grp_num * grp_esz, bd_off + bd_num * bd_esz)
        tdata = f.read(table_size)

        extents = []
        for i in range(ext_num):
            o = ext_off + i * ext_esz
            num_sectors, target_type, target_data, target_source = struct.unpack_from("<QIQI", tdata, o)
            extents.append((num_sectors, target_type, target_data, target_source))

        parts = []
        for i in range(part_num):
            o = part_off + i * part_esz
            name = tdata[o:o+36].split(b"\x00", 1)[0].decode("utf-8")
            attrs, first_ext, num_exts, grp_idx = struct.unpack_from("<IIII", tdata, o + 36)
            total_bytes = sum(extents[first_ext + j][0] * LP_SECTOR_SIZE for j in range(num_exts))
            parts.append((name, attrs, first_ext, num_exts, grp_idx, total_bytes))
            print(f"  part[{i}]: {name:20s} exts={num_exts} size={total_bytes} ({total_bytes/1024/1024:.1f} MiB)")

        return parts, extents

def extract_part(super_path, out_dir, target_names=None, base_offset=0):
    os.makedirs(out_dir, exist_ok=True)
    parts, extents = parse_super(super_path, base_offset)
    with open(super_path, "rb") as f:
        for name, attrs, first_ext, num_exts, grp_idx, total_bytes in parts:
            if total_bytes == 0:
                continue
            if target_names and name not in target_names:
                continue
            out_path = os.path.join(out_dir, f"{name}.img")
            print(f"Extracting {name} -> {out_path} ({total_bytes/1024/1024:.1f} MiB)...")
            with open(out_path, "wb") as out:
                for j in range(num_exts):
                    num_sectors, target_type, target_data, target_source = extents[first_ext + j]
                    length = num_sectors * LP_SECTOR_SIZE
                    if target_type == 0:  # LINEAR
                        f.seek(base_offset + target_data * LP_SECTOR_SIZE)
                        rem = length
                        while rem > 0:
                            chunk = f.read(min(rem, 8 * 1024 * 1024))
                            if not chunk:
                                raise EOFError("Unexpected EOF")
                            out.write(chunk)
                            rem -= len(chunk)
                    elif target_type == 1:  # ZERO
                        out.seek(length, os.SEEK_CUR)
                    else:
                        raise ValueError(f"Unknown extent type: {target_type}")
                out.truncate(total_bytes)
    print("DONE")

if __name__ == "__main__":
    sup = sys.argv[1]
    base_off = int(sys.argv[2])
    mode = sys.argv[3] if len(sys.argv) > 3 else "list"
    if mode == "list":
        parse_super(sup, base_off)
    elif mode == "extract":
        out_dir = sys.argv[4]
        names = set(sys.argv[5:]) if len(sys.argv) > 5 else None
        extract_part(sup, out_dir, names, base_off)
