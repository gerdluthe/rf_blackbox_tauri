/* USB-Reset ueber usbfs: das Datei-Handle kommt von UsbDeviceConnection.getFileDescriptor(), daher ohne Root. */
#include <jni.h>
#include <errno.h>
#include <sys/ioctl.h>
#include <linux/usbdevice_fs.h>

JNIEXPORT jint JNICALL
Java_de_gerd_rfloganalyzer_HeliUsbPlugin_usbReset(JNIEnv *env, jclass cls, jint fd) {
    (void) env; (void) cls;
    int r = ioctl(fd, USBDEVFS_RESET, 0);
    return r < 0 ? -errno : r;
}
