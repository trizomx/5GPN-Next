package io.github.trizomx.dnstile;

import android.app.Activity;
import android.app.StatusBarManager;
import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.*;
import android.service.quicksettings.TileService;
import android.text.InputType;
import android.view.*;
import android.widget.*;

public final class Setup extends Activity {
    private final Spinner[] modes = new Spinner[2];
    private final EditText[] names = new EditText[2];
    private TextView status;
    private LinearLayout grant;
    private static final int INK = 0xff142f2d, MUTED = 0xff47615c, GREEN = 0xff006958;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private LinearLayout column(ViewGroup parent, int pad) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));
        parent.addView(l,-1,-2);
        return l;
    }

    private TextView text(LinearLayout parent, String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0,dp(5),0,dp(5));
        parent.addView(t,-1,-2);
        return t;
    }

    private void button(LinearLayout parent, String label, View.OnClickListener click, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(primary ? 0xffffffff : GREEN);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? GREEN : 0xffe0eeea));
        b.setOnClickListener(click);
        parent.addView(b,-1,dp(56));
    }

    private void editor(LinearLayout root, int i, Bundle state) {
        Profile p = Profile.load(this,i);
        LinearLayout card = column(root,14);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(0xffffffff);
        card.setBackground(bg);
        ((LinearLayout.LayoutParams)card.getLayoutParams()).bottomMargin = dp(12);
        String label = i == 0 ? "点亮" : "熄灭";
        text(card, label + "时使用",17,i == 0 ? GREEN : INK).setTypeface(null,1);
        Spinner s = modes[i] = new Spinner(this);
        s.setContentDescription(label + "模式");
        s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"指定主机名 (DoT)", "自动", "关闭专用 DNS"}));
        card.addView(s,-1,dp(48));
        EditText e = names[i] = new EditText(this);
        e.setHint(i == 0 ? "填写你的 5GPN 域名" : "dot.pub");
        e.setTextColor(INK);
        e.setTextSize(17);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setText(state == null ? p.host : state.getString("h"+i));
        card.addView(e,-1,dp(48));
        s.setSelection(state == null ? p.mode : state.getInt("m"+i));
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                e.setVisibility(pos == 0 ? View.VISIBLE : View.GONE);
            }
            public void onNothingSelected(AdapterView<?> a) {}
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        for (int i=0;i<2;i++) {
            out.putInt("m"+i,modes[i].getSelectedItemPosition());
            out.putString("h"+i,names[i].getText().toString());
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout root = column(scroll,20);
        text(root,"5GPN DNS",28,INK).setTypeface(null,1);
        status = text(root,"",15,GREEN);
        text(root,"轻点磁贴切换，长按修改设置。熄灭时默认使用腾讯加密 DNS。",14,MUTED);
        editor(root,0,state);
        editor(root,1,state);
        button(root,"保存两个档位",v -> save(),true);
        text(root,"保存不会改变当前 DNS。若域名不可达，请在系统设置中搜索「专用 DNS」并选「自动」。",14,MUTED);
        if (Build.VERSION.SDK_INT >= 33) button(root,"添加到控制中心", v -> {
            getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this,DnsTile.class),"5GPN",Icon.createWithResource(this,getApplicationInfo().icon),
                getMainExecutor(),result -> toast(result == 1 ? "已添加" : result == 2 ? "添加成功" : "请在控制中心编辑磁贴"));
        },false);
        grant = column(root,0);
        text(grant,"需要通过电脑 ADB 授予写入系统设置权限。此权限也能修改 DNS 以外的设置。",14,MUTED);
        text(grant,"adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS",13,INK).setTextIsSelectable(true);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean ok = Profile.granted(this);
        status.setText((ok ? "已授权" : "待授权") + "   ·   当前  " + Profile.current(this).label());
        grant.setVisibility(ok ? View.GONE : View.VISIBLE);
    }

    private void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }

    private void save() {
        SharedPreferences.Editor prefs = getSharedPreferences("profiles",0).edit();
        Profile[] p = new Profile[2];
        for (int i=0;i<2;i++) {
            p[i] = new Profile(modes[i].getSelectedItemPosition(),names[i].getText().toString());
            if (!p[i].valid()) {
                names[i].setError("只填域名，不含协议、端口或路径");
                names[i].requestFocus();
                return;
            }
            prefs.putInt("m"+i,p[i].mode).putString("h"+i,p[i].host);
        }
        if (p[0].matches(p[1])) { toast("请选择两个不同的档位"); return; }
        prefs.apply();
        TileService.requestListeningState(this,new ComponentName(this,DnsTile.class));
        toast("已保存，点击磁贴即可切换");
    }
}
