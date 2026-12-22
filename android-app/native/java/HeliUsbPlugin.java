package de.gerd.rfloganalyzer;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Heli-USB: Flybarless-Regler (Rotorflight) per USB-OTG finden, in den Massenspeicher-Modus schalten
 * und die USB-Verbindung zuruecksetzen (USBDEVFS_RESET ueber die vom System erteilte Geraete-Freigabe, ohne Root).
 */
@CapacitorPlugin(name = "HeliUsb")
public class HeliUsbPlugin extends Plugin {
    private static final String ACTION_PERM = "de.gerd.rfloganalyzer.USB_PERMISSION";
    private static boolean nativeOk;

    static {
        try { System.loadLibrary("heliusb"); nativeOk = true; } catch (Throwable t) { nativeOk = false; }
    }

    private static native int usbReset(int fd);

    private UsbManager mgr() { return (UsbManager) getContext().getSystemService(Context.USB_SERVICE); }

    private UsbDevice find(int id) {
        for (UsbDevice d : mgr().getDeviceList().values()) if (d.getDeviceId() == id) return d;
        return null;
    }

    private static String mode(UsbDevice d) {
        boolean msc = false, cdc = false, dfu = false;
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            int c = d.getInterface(i).getInterfaceClass();
            if (c == UsbConstants.USB_CLASS_MASS_STORAGE) msc = true;
            if (c == UsbConstants.USB_CLASS_COMM || c == UsbConstants.USB_CLASS_CDC_DATA) cdc = true;
            if (c == UsbConstants.USB_CLASS_APP_SPEC) dfu = true;
        }
        return msc ? "msc" : cdc ? "serial" : dfu ? "dfu" : "other";
    }

    @PluginMethod
    public void list(PluginCall call) {
        JSArray arr = new JSArray();
        for (UsbDevice d : mgr().getDeviceList().values()) {
            JSObject o = new JSObject();
            o.put("id", d.getDeviceId());
            o.put("vid", d.getVendorId());
            o.put("pid", d.getProductId());
            String name = null;
            try { name = d.getProductName(); } catch (Throwable ignored) { }
            String maker = null;
            try { maker = d.getManufacturerName(); } catch (Throwable ignored) { }
            o.put("name", name == null ? "" : name);
            o.put("maker", maker == null ? "" : maker);
            o.put("mode", mode(d));
            o.put("permission", mgr().hasPermission(d));
            arr.put(o);
        }
        JSObject r = new JSObject();
        r.put("devices", arr);
        r.put("resetAvailable", nativeOk);
        call.resolve(r);
    }

    /** Freigabe anfragen (Systemdialog), dann work ausfuehren. */
    private void withPermission(final PluginCall call, final UsbDevice dev, final Runnable work) {
        if (mgr().hasPermission(dev)) { work.run(); return; }
        final Context ctx = getContext();
        BroadcastReceiver rx = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                try { ctx.unregisterReceiver(this); } catch (Throwable ignored) { }
                if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) work.run();
                else call.reject("Zugriff auf das USB-Geraet wurde nicht erlaubt.");
            }
        };
        IntentFilter f = new IntentFilter(ACTION_PERM);
        if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(rx, f, Context.RECEIVER_NOT_EXPORTED);
        else ctx.registerReceiver(rx, f);
        Intent i = new Intent(ACTION_PERM);
        i.setPackage(ctx.getPackageName());
        int fl = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        mgr().requestPermission(dev, PendingIntent.getBroadcast(ctx, 0, i, fl));
    }

    @PluginMethod
    public void reset(final PluginCall call) {
        final UsbDevice dev = find(call.getInt("id", -1));
        if (dev == null) { call.reject("Geraet nicht gefunden - Kabel steckt nicht mehr oder Liste veraltet."); return; }
        if (!nativeOk) { call.reject("Reset-Modul fehlt in dieser App-Version."); return; }
        withPermission(call, dev, new Runnable() { public void run() {
            UsbDeviceConnection con = mgr().openDevice(dev);
            if (con == null) { call.reject("USB-Verbindung konnte nicht geoeffnet werden."); return; }
            int r = usbReset(con.getFileDescriptor());
            try { con.close(); } catch (Throwable ignored) { }
            if (r < 0) { call.reject("USB-Reset abgelehnt (Fehler " + (-r) + "). Kabel kurz abziehen und neu stecken."); return; }
            call.resolve();
        }});
    }

    /** MSP_SET_REBOOT (68) mit Typ 2 = Massenspeicher; Rueckfall: CLI-Befehl "msc". */
    @PluginMethod
    public void toMassStorage(final PluginCall call) {
        final UsbDevice dev = find(call.getInt("id", -1));
        if (dev == null) { call.reject("Geraet nicht gefunden."); return; }
        withPermission(call, dev, new Runnable() { public void run() {
            UsbInterface ctrl = null, data = null;
            for (int i = 0; i < dev.getInterfaceCount(); i++) {
                UsbInterface it = dev.getInterface(i);
                if (it.getInterfaceClass() == UsbConstants.USB_CLASS_COMM && ctrl == null) ctrl = it;
                if (it.getInterfaceClass() == UsbConstants.USB_CLASS_CDC_DATA && data == null) data = it;
            }
            if (data == null) { call.reject("Kein serieller USB-Anschluss gefunden - ist der Regler schon im Massenspeicher-Modus?"); return; }
            UsbEndpoint out = null, in = null;
            for (int e = 0; e < data.getEndpointCount(); e++) {
                UsbEndpoint ep = data.getEndpoint(e);
                if (ep.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) out = ep; else in = ep;
            }
            if (out == null) { call.reject("Kein Sende-Endpunkt am seriellen Anschluss."); return; }
            UsbDeviceConnection con = mgr().openDevice(dev);
            if (con == null) { call.reject("USB-Verbindung konnte nicht geoeffnet werden."); return; }
            try {
                if (ctrl != null) con.claimInterface(ctrl, true);
                con.claimInterface(data, true);
                int ci = ctrl != null ? ctrl.getId() : 0;
                byte[] lc = { 0x00, (byte) 0xC2, 0x01, 0x00, 0, 0, 8 }; // 115200 8N1
                con.controlTransfer(0x21, 0x20, 0, ci, lc, lc.length, 500);
                con.controlTransfer(0x21, 0x22, 0x03, ci, null, 0, 500);  // DTR + RTS
                byte[] msp = { '$', 'M', '<', 1, 68, 2, (byte) (1 ^ 68 ^ 2) };
                int n = con.bulkTransfer(out, msp, msp.length, 1000);
                if (n != msp.length) {
                    // Rueckfall ueber die CLI
                    byte[] a = "#\r\n".getBytes();
                    con.bulkTransfer(out, a, a.length, 1000);
                    Thread.sleep(300);
                    byte[] b = "msc\r\n".getBytes();
                    n = con.bulkTransfer(out, b, b.length, 1000);
                    if (n != b.length) { call.reject("Befehl konnte nicht gesendet werden."); return; }
                }
                call.resolve();
            } catch (InterruptedException ie) {
                call.reject("Abgebrochen.");
            } finally {
                try { con.close(); } catch (Throwable ignored) { }
            }
        }});
    }
}
