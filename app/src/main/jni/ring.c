#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <linux/input.h>
#include <poll.h>
#include <stdio.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>

#define JNI(name) Java_io_github_error0327_rokidsettings_RingHelper_##name
#define HAS(bits, bit) (bits[(bit) / 8] & (1 << ((bit) % 8)))

// Open only the D06 Bluetooth mouse endpoint. Never read the keyboard,
// consumer-control or temple touchpad streams, even if event numbers change.
JNIEXPORT jint JNICALL JNI(grab)(JNIEnv *env, jclass cls) {
    int result = -1;
    for (int i = 0; i < 64; i++) {
        char path[48], name[256] = {0};
        sprintf(path, "/dev/input/event%d", i);
        int fd = open(path, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
        if (fd < 0) {
            if (errno == EACCES) result = -2;
            continue;
        }
        struct input_id id;
        unsigned char rel[REL_CNT / 8 + 1] = {0}, keys[KEY_CNT / 8 + 1] = {0};
        if (ioctl(fd, EVIOCGID, &id) == 0 && id.bustype == BUS_BLUETOOTH &&
            id.vendor == 0x248a && id.product == 0x0101 &&
            ioctl(fd, EVIOCGNAME(sizeof(name)-1), name) > 0 &&
            strstr(name, "D06 Pro") && strstr(name, "Mouse") &&
            ioctl(fd, EVIOCGBIT(EV_REL, sizeof(rel)), rel) > 0 &&
            HAS(rel, REL_X) && HAS(rel, REL_Y) &&
            ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(keys)), keys) > 0 && HAS(keys, BTN_LEFT)) {
            // Don't steal a release from Android during an existing drag.
            if (ioctl(fd, EVIOCGKEY(sizeof(keys)), keys) >= 0 &&
                !HAS(keys, BTN_LEFT) && !HAS(keys, BTN_RIGHT)) {
                if (ioctl(fd, EVIOCGRAB, 1) == 0) return fd;
                result = -2;
            }
        }
        close(fd);
    }
    return result;
}

// frame = relative x, y, vertical wheel, horizontal wheel, held buttons, key code and value.
// Preserve partial reports between polls. On dropped events, fail open.
JNIEXPORT jint JNICALL JNI(readFrame)(JNIEnv *env, jclass cls, jint fd, jintArray frame, jint timeout_ms) {
    struct pollfd p = { .fd = fd, .events = POLLIN };
    int ready = poll(&p, 1, timeout_ms);
    if (ready <= 0) return ready;
    jint values[7];
    (*env)->GetIntArrayRegion(env, frame, 0, 7, values);
    struct input_event e;
    while (read(fd, &e, sizeof(e)) == sizeof(e)) {
        if (e.type == EV_SYN && e.code == SYN_DROPPED) return -1;
        if (e.type == EV_SYN && e.code == SYN_REPORT) {
            (*env)->SetIntArrayRegion(env, frame, 0, 7, values);
            return 1;
        }
        if (e.type == EV_REL) {
            if (e.code == REL_X) values[0] += e.value;
            if (e.code == REL_Y) values[1] += e.value;
            if (e.code == REL_WHEEL) values[2] += e.value;
            if (e.code == REL_HWHEEL) values[3] += e.value;
        }
        if (e.type == EV_KEY && e.code >= BTN_LEFT && e.code <= BTN_EXTRA) {
            int mask = 1 << (e.code - BTN_LEFT);
            if (e.value) values[4] |= mask;
            else values[4] &= ~mask;
        } else if (e.type == EV_KEY) {
            values[5] = e.code;
            values[6] = e.value;
        }
    }
    if (errno != EAGAIN || (p.revents & (POLLHUP | POLLERR))) return -1;
    (*env)->SetIntArrayRegion(env, frame, 0, 7, values);
    return 0;
}

JNIEXPORT void JNICALL JNI(release)(JNIEnv *env, jclass cls, jint fd) {
    close(fd); // EVIOCGRAB also ends on process death.
}
