package io.github.trizomx.dnstile;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings.Global;
import java.util.Locale;

final class Profile {
    static final String MODE = "private_dns_mode", HOST = "private_dns_specifier";
    static final String[] MODES = {"hostname", "opportunistic", "off"};
    final int mode;
    final String host;

    Profile(int mode, String host) {
        this.mode = mode;
        this.host = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
    }

    static Profile load(Context c, int slot) {
        SharedPreferences p = c.getSharedPreferences("profiles", 0);
        return new Profile(p.getInt("m"+slot, 0), p.getString("h"+slot, slot == 0 ? "" : "dot.pub"));
    }

    static Profile current(Context c) {
        String mode = Global.getString(c.getContentResolver(), MODE);
        if (mode == null) mode = Global.getString(c.getContentResolver(), "private_dns_default_mode");
        int index = "hostname".equals(mode) ? 0 : "off".equals(mode) ? 2 : 1;
        return new Profile(index, Global.getString(c.getContentResolver(), HOST));
    }

    boolean matches(Profile other) {
        return mode == other.mode && (mode != 0 || host.equals(other.host));
    }

    boolean valid() {
        if (mode != 0) return true;
        if (host.length() > 253 || !host.contains(".") || host.matches("[0-9.]+")) return false;
        for (String s : host.split("\\.", -1)) {
            if (!s.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) return false;
        }
        return true;
    }

    String label() {
        if (mode == 1) return "自动";
        if (mode == 2) return "关闭";
        return host.equals("dot.pub") ? "腾讯 · dot.pub" : host;
    }

    static boolean granted(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == 0;
    }

    boolean apply(Context c) {
        if (!valid() || !granted(c)) return false;
        try {
            if (mode == 0 && !Global.putString(c.getContentResolver(), HOST, host)) return false;
            return Global.putString(c.getContentResolver(), MODE, MODES[mode])
                    && matches(current(c));
        } catch (SecurityException denied) {
            return false;
        }
    }
}
