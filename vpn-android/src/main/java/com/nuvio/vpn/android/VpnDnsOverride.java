package com.nuvio.vpn.android;

import android.content.Context;
import android.util.AtomicFile;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Optional numeric DNS server used instead of the server supplied by the VPN profile. */
final class VpnDnsOverride {
    private static final int MAX_BYTES = 64;

    private VpnDnsOverride() {}

    static String read(Context context) throws IOException {
        AtomicFile file = file(context);
        File base = file.getBaseFile();
        if (!base.exists() && !new File(base.getPath() + ".bak").exists()) return "";
        try (InputStream input = file.openRead(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (bytes.size() + count > MAX_BYTES) throw new IOException("Invalid custom DNS server.");
                bytes.write(buffer, 0, count);
            }
            String value = new String(bytes.toByteArray(), StandardCharsets.US_ASCII).trim();
            if (!value.isEmpty() && !isValidAddress(value)) throw new IOException("Invalid custom DNS server.");
            return value;
        }
    }

    static void write(Context context, String input) throws IOException {
        String value = input == null ? "" : input.trim();
        if (!value.isEmpty() && !isValidAddress(value)) throw new IOException("Enter a valid IPv4 or IPv6 DNS address.");
        AtomicFile file = file(context);
        if (value.isEmpty()) {
            file.delete();
            return;
        }
        FileOutputStream output = file.startWrite();
        try {
            output.write(value.getBytes(StandardCharsets.US_ASCII));
            file.finishWrite(output);
        } catch (IOException | RuntimeException failure) {
            file.failWrite(output);
            throw failure;
        }
    }

    static String[] replace(Context context, String[] profileServers) throws IOException {
        String custom = read(context);
        return custom.isEmpty() ? profileServers : new String[]{custom};
    }

    static boolean isValidAddress(String value) {
        if (value == null || !OpenVpnTun.numericAddress(value)) return false;
        try {
            java.net.InetAddress address = java.net.InetAddress.getByName(value);
            return value.indexOf(':') >= 0
                    ? address instanceof java.net.Inet6Address
                    : address instanceof java.net.Inet4Address;
        } catch (Exception invalid) {
            return false;
        }
    }

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getApplicationContext().getNoBackupFilesDir(), "vpn-dns-override-v1"));
    }
}
