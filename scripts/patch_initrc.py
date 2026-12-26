import sys

p = "/home/antigravity/android18-pc/work/hybrid_root/system/etc/init/hw/init.rc"
txt = open(p, "r").read()

# 1. Add /linkerconfig bootstrap dirs & empty ld.config.txt before start ueventd
old_uevent = "    start ueventd\n"
new_uevent = """    # Set up linker config subdirectories based on mount namespaces (required with pc-init)
    mkdir /linkerconfig/bootstrap 0755
    mkdir /linkerconfig/default 0755
    write /linkerconfig/bootstrap/ld.config.txt \\#
    write /linkerconfig/default/ld.config.txt \\#
    chmod 644 /linkerconfig/bootstrap/ld.config.txt
    chmod 644 /linkerconfig/default/ld.config.txt
    mount none /linkerconfig/bootstrap /linkerconfig bind rec

    start ueventd
"""
assert old_uevent in txt, "start ueventd not found"
if "/linkerconfig/bootstrap" not in txt:
    txt = txt.replace(old_uevent, new_uevent, 1)

# 2. Wait for /dev/loop-control and /dev/device-mapper (created by ueventd) before apexd-bootstrap
old_apex = "    exec_start apexd-bootstrap\n    perform_apex_config\n"
new_apex = """    # Wait for ueventd to populate loop-control and device-mapper before apexd-bootstrap
    wait /dev/loop-control 45
    exec_start apexd-bootstrap
    perform_apex_config

    # Required by boringssl_self_test64_vendor (from CapivaOS init.rc)
    mkdir /dev/boringssl 0755 root root
    mkdir /dev/boringssl/selftest 0755 root root
"""
assert old_apex in txt, "exec_start apexd-bootstrap not found"
if "wait /dev/loop-control" not in txt:
    txt = txt.replace(old_apex, new_apex, 1)

open(p, "w").write(txt)
print("PATCHED init.rc OK")
