#define _GNU_SOURCE
#include <errno.h>
#include <linux/bpf.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/syscall.h>
#include <unistd.h>

static int bpf_obj_get(const char *path) {
    union bpf_attr attr;
    memset(&attr, 0, sizeof(attr));
    attr.pathname = (uint64_t)(uintptr_t)path;
    return (int)syscall(__NR_bpf, BPF_OBJ_GET, &attr, sizeof(attr));
}

static int bpf_obj_pin(int fd, const char *path) {
    union bpf_attr attr;
    memset(&attr, 0, sizeof(attr));
    attr.pathname = (uint64_t)(uintptr_t)path;
    attr.bpf_fd = (uint32_t)fd;
    return (int)syscall(__NR_bpf, BPF_OBJ_PIN, &attr, sizeof(attr));
}

static int bpf_map_create(uint32_t type, uint32_t ksz, uint32_t vsz, uint32_t max_e) {
    union bpf_attr attr;
    memset(&attr, 0, sizeof(attr));
    attr.map_type = type;
    attr.key_size = ksz;
    attr.value_size = vsz;
    attr.max_entries = max_e;
    return (int)syscall(__NR_bpf, BPF_MAP_CREATE, &attr, sizeof(attr));
}

static void pin_new_map(FILE *kf, const char *path, uint32_t type,
                        uint32_t ksz, uint32_t vsz, uint32_t max_e,
                        uid_t uid, gid_t gid, mode_t mode) {
    int fd = bpf_map_create(type, ksz, vsz, max_e);
    if (fd < 0) {
        if (kf) fprintf(kf, "a18pc-bpf-alias: create %s failed: %d\n", path, errno);
        return;
    }
    unlink(path);
    if (bpf_obj_pin(fd, path) != 0) {
        if (kf) fprintf(kf, "a18pc-bpf-alias: pin-new %s failed: %d\n", path, errno);
    } else {
        int r1 = chown(path, uid, gid);
        int r2 = chmod(path, mode);
        (void)r1; (void)r2;
        if (kf) fprintf(kf, "a18pc-bpf-alias: created %s (t=%u k=%u v=%u m=%u uid=%u gid=%u mode=%o)\n",
                        path, type, ksz, vsz, max_e, uid, gid, mode);
    }
    close(fd);
}

struct alias { const char *src; const char *dst; };

int main(void) {
    static const struct alias aliases[] = {
        { "/sys/fs/bpf/net_shared/map_clatd_clat_egress4_map",
          "/sys/fs/bpf/net_shared/map_offload_clat_egress4_map" },
        { "/sys/fs/bpf/net_shared/map_clatd_clat_ingress6_map",
          "/sys/fs/bpf/net_shared/map_offload_clat_ingress6_map" },
        { "/sys/fs/bpf/net_shared/prog_clatd_schedcls_egress4_clat_rawip",
          "/sys/fs/bpf/net_shared/prog_offload_schedcls_egress4_clat_rawip" },
        { "/sys/fs/bpf/net_shared/prog_clatd_schedcls_ingress6_clat_ether",
          "/sys/fs/bpf/net_shared/prog_offload_schedcls_ingress6_clat_ether" },
        { "/sys/fs/bpf/net_shared/prog_clatd_schedcls_ingress6_clat_rawip",
          "/sys/fs/bpf/net_shared/prog_offload_schedcls_ingress6_clat_rawip" },
        { "/sys/fs/bpf/net_shared/map_dscpPolicy_ipv4_dscp_policies_map",
          "/sys/fs/bpf/netd_shared/map_netd_ipv4_dscp_policies_map" },
        { "/sys/fs/bpf/net_shared/map_dscpPolicy_ipv6_dscp_policies_map",
          "/sys/fs/bpf/netd_shared/map_netd_ipv6_dscp_policies_map" },
        { "/sys/fs/bpf/netd_shared/prog_netd_sockops_accecn_option",
          "/sys/fs/bpf/netd_shared/prog_netd_sockops_prog" },
        { "/sys/fs/bpf/net_shared/prog_dscpPolicy_schedcls_set_dscp_ether",
          "/sys/fs/bpf/netd_shared/prog_netd_schedcls_set_dscp_ether" },
    };
    FILE *kf = fopen("/dev/kmsg", "w");

    for (size_t i = 0; i < sizeof(aliases)/sizeof(aliases[0]); i++) {
        struct stat st;
        if (stat(aliases[i].src, &st) != 0) {
            if (kf) fprintf(kf, "a18pc-bpf-alias: stat %s failed: %d\n", aliases[i].src, errno);
            continue;
        }
        int fd = bpf_obj_get(aliases[i].src);
        if (fd < 0) {
            if (kf) fprintf(kf, "a18pc-bpf-alias: get %s failed: %d\n", aliases[i].src, errno);
            continue;
        }
        unlink(aliases[i].dst);
        if (bpf_obj_pin(fd, aliases[i].dst) != 0) {
            if (kf) fprintf(kf, "a18pc-bpf-alias: pin %s failed: %d\n", aliases[i].dst, errno);
        } else {
            int r1 = chown(aliases[i].dst, st.st_uid, st.st_gid);
            int r2 = chmod(aliases[i].dst, st.st_mode & 0777);
            (void)r1; (void)r2;
            if (kf) fprintf(kf, "a18pc-bpf-alias: pinned %s -> %s (uid=%u gid=%u mode=%o)\n",
                            aliases[i].src, aliases[i].dst, st.st_uid, st.st_gid, st.st_mode & 0777);
        }
        close(fd);
    }

    // Replace ingress_discard_map (CapivaOS val=8 -> Android 18 val=4)
    const char *idm = "/sys/fs/bpf/netd_shared/map_netd_ingress_discard_map";
    struct stat ist;
    uid_t uid = 0; gid_t gid = 3007; mode_t mode = 0660;
    if (stat(idm, &ist) == 0) {
        uid = ist.st_uid; gid = ist.st_gid; mode = ist.st_mode & 0777;
    }
    pin_new_map(kf, idm, BPF_MAP_TYPE_HASH, 16, 4, 100, uid, gid, mode);

    // Create Android 18 flag maps if missing
    if (access("/sys/fs/bpf/netd_shared/map_netd_loopback_permission_enabled_map", F_OK) != 0) {
        pin_new_map(kf, "/sys/fs/bpf/netd_shared/map_netd_loopback_permission_enabled_map",
                    BPF_MAP_TYPE_ARRAY, 4, 1, 1, 0, 3007, 0660);
    }
    if (access("/sys/fs/bpf/netd_shared/map_netd_require_internet_permission_map", F_OK) != 0) {
        pin_new_map(kf, "/sys/fs/bpf/netd_shared/map_netd_require_internet_permission_map",
                    BPF_MAP_TYPE_ARRAY, 4, 1, 1, 0, 3007, 0660);
    }

    if (kf) fclose(kf);
    return 0;
}
