package io.github.trizomx.dnstile;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

public final class DnsTile extends TileService {
    @Override public void onStartListening() {
        super.onStartListening();
        refresh();
    }

    private void refresh() {
        Tile t = getQsTile();
        if (t == null) return;
        Profile on = Profile.load(this, 0), off = Profile.load(this, 1);
        Profile now = Profile.current(this);
        boolean active = on.valid() && on.matches(now);
        String note = !on.valid() ? "请设置域名" : !Profile.granted(this) ? "待授权"
                : active || off.matches(now) ? now.label() : "其他 · " + now.label();
        t.setLabel("5GPN");
        t.setSubtitle(note);
        t.setContentDescription("5GPN " + note);
        t.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::toggle);
        else toggle();
    }

    private void toggle() {
        Profile on = Profile.load(this, 0), off = Profile.load(this, 1);
        if (!Profile.granted(this) || !on.valid() || !off.valid() || on.matches(off)) {
            Intent intent = new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
            } else startActivityAndCollapse(intent);
            return;
        }
        Profile next = on.matches(Profile.current(this)) ? off : on;
        if (!next.apply(this)) Toast.makeText(this, "切换失败，请检查系统专用 DNS 和授权", Toast.LENGTH_LONG).show();
        refresh();
    }
}
