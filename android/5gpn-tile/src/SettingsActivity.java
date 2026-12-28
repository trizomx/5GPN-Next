package io.github.trizomx.dnstile;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import static android.content.pm.PackageManager.*;
import android.graphics.drawable.*;
import android.os.*;
import android.service.quicksettings.TileService;
import android.text.InputType;
import android.view.*;
import android.widget.*;

public final class SettingsActivity extends Activity {
    private final int[] modes = new int[2];
    private final EditText[] names = new EditText[2];
    private TextView badge, status;
    private Boolean iconAfterExit;
    private TextView hint;
    private LinearLayout grant;
    private int ink, muted, paper, line, soft;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable box(int color, int radius, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (edge != 0) d.setStroke(dp(1), edge);
        return d;
    }

    private void add(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin = dp(top);
        parent.addView(v,lp);
    }

    private LinearLayout layout(LinearLayout parent, boolean row, int top) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (row) l.setGravity(Gravity.CENTER_VERTICAL);
        if (parent != null) add(parent,l,top);
        return l;
    }

    private TextView text(LinearLayout parent, String value, int size, int color, int top) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(dp(2),1);
        add(parent,t,top);
        return t;
    }

    private void button(LinearLayout parent, String label, View.OnClickListener click, boolean primary) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setStateListAnimator(null); b.setElevation(0);
        b.setText(label);
        b.setTextSize(15);
        b.setMinHeight(dp(48));
        b.setTextColor(primary ? paper : ink);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x55888888),
                box(primary ? ink : paper,10,primary ? 0 : line),null));
        b.setOnClickListener(click);
        add(parent,b,primary ? 22 : 10);
    }

    private void editor(LinearLayout root, int i, Bundle state) {
        Profile p = Profile.load(this,i);
        modes[i] = state == null ? p.mode : state.getInt("m"+i);
        String title = i == 0 ? "磁贴点亮时" : "磁贴熄灭时";
        LinearLayout heading = layout(root,true,22);
        View dot = new View(this);
        dot.setBackground(box(i == 0 ? ink : paper,6,ink));
        heading.addView(dot,dp(10),dp(10));
        TextView label = text(heading,title,16,ink,0);
        label.setTypeface(null,1);
        label.setPadding(dp(9),0,0,0);
        LinearLayout rail = layout(root,true,10);
        rail.setBackground(box(soft,10,0));
        rail.setPadding(dp(3),dp(3),dp(3),dp(3));
        EditText e = names[i] = new EditText(this);
        e.setHint(i == 0 ? "输入 5GPN 主机名" : "例如 dot.pub");
        e.setContentDescription(title+"的 DNS 主机名");
        e.setTextColor(ink);
        e.setHintTextColor(muted);
        e.setTextSize(15);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setText(state == null ? p.host : state.getString("h"+i));
        e.setBackground(box(paper,9,line));
        e.setOnFocusChangeListener((v,focused)->v.setBackground(box(paper,9,focused ? ink : line)));
        e.setPadding(dp(14),dp(10),dp(14),dp(10));
        e.setMinHeight(dp(48));
        add(root,e,10);
        String[] labels = {"指定域名","自动","关闭"};
        Runnable refresh = () -> {
            for (int k=0;k<3;k++) {
                boolean active = modes[i] == k;
                Button b = (Button)rail.getChildAt(k);
                b.setSelected(active);
                b.setTextColor(active ? ink : muted);
                b.setBackground(active ? box(paper,8,line) : null);
            }
            e.setVisibility(modes[i] == 0 ? View.VISIBLE : View.GONE);
        };
        for (int j=0;j<3;j++) {
            int index = j;
            Button b = new Button(this);
            b.setText(labels[j]);
            b.setContentDescription(title+"，"+labels[j]);
            b.setTextSize(14);
            b.setMinHeight(dp(48));
            b.setPadding(dp(2),dp(5),dp(2),dp(5));
            b.setStateListAnimator(null);
            b.setOnClickListener(v->{modes[i]=index; refresh.run();});
            rail.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        }
        refresh.run();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("expanded",grant.getVisibility()==View.VISIBLE);
        for (int i=0;i<2;i++) {
            out.putInt("m"+i,modes[i]);
            out.putString("h"+i,names[i].getText().toString());
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        boolean dark = (getResources().getConfiguration().uiMode & 0x30) == 0x20;
        Window window = getWindow();
        FrameLayout safe = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        safe.addView(scroll,-1,-1);
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        window.setStatusBarColor(0);
        window.setStatusBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            // Draw the page behind the system bar but keep controls in the safe area.
            safe.setOnApplyWindowInsetsListener((view,insets) -> {
                android.graphics.Insets bars = insets.getInsetsIgnoringVisibility(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard));
                return insets;
            });
        }
        else {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
            safe.setOnApplyWindowInsetsListener((view,insets) -> {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
                return insets.consumeSystemWindowInsets();
            });
        }
        ink = dark ? 0xfffafafa : 0xff101012;
        paper = dark ? 0xff09090b : 0xffffffff;
        muted = dark ? 0xffa1a1aa : 0xff64646d;
        line = dark ? 0xff38383e : 0xffdedee3;
        soft = dark ? 0xff222225 : 0xfff3f3f5;
        LinearLayout root = layout(null,false,0);
        root.setPadding(dp(22),dp(14),dp(22),dp(24));
        root.setFocusableInTouchMode(true);
        scroll.addView(root,-1,-2);
        LinearLayout header = layout(root,true,0);
        ImageView mark = new ImageView(this);
        mark.setImageResource(getResources().getIdentifier("tile","drawable",getPackageName()));
        mark.setColorFilter(paper);
        mark.setPadding(dp(8),dp(8),dp(8),dp(8));
        mark.setBackground(box(ink,10,0));
        header.addView(mark,dp(40),dp(40));
        TextView brand = text(header,"5GPN DNS",19,ink,0);
        brand.setTypeface(null,1);
        brand.setPadding(dp(11),0,0,0);
        brand.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        badge = text(header,"",12,ink,0);
        badge.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        badge.setBackground(box(soft,15,0));
        badge.setPadding(dp(10),dp(5),dp(10),dp(5));
        LinearLayout summary = layout(root,true,0);
        summary.setGravity(Gravity.TOP);
        LinearLayout title = layout(null,false,0);
        summary.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView heading = text(title,"专用 DNS",28,ink,28);
        heading.setTypeface(null,1);
        heading.setMaxLines(1);
        heading.setAutoSizeTextTypeUniformWithConfiguration(18,28,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        status = text(title,"",14,muted,6);
        grant = layout(null,false,0);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(0,-2,1.55f);
        gp.leftMargin = dp(10);
        gp.topMargin = dp(2);
        summary.addView(grant,gp);
        grant.setClipChildren(false);
        View arrow = new View(this);
        arrow.setBackgroundColor(soft);
        arrow.setRotation(45);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(11),dp(11));
        ap.gravity = Gravity.RIGHT;
        ap.rightMargin = dp(24);
        ap.bottomMargin = -dp(6);
        grant.addView(arrow,ap);
        LinearLayout bubble = layout(grant,false,0);
        bubble.setBackground(box(soft,13,0));
        bubble.setPadding(dp(12),dp(9),dp(10),dp(9));
        text(bubble,"请开启 USB 调试，\n连接电脑用 ADB 授权。",13,ink,0);
        text(bubble,"查看步骤和命令  ›",13,ink,5).setTypeface(null,1);
        grant.setOnClickListener(v -> showGrant());
        grant.setVisibility(state == null || state.getBoolean("expanded",true) ? View.VISIBLE : View.GONE);
        badge.setOnClickListener(v -> {
            grant.setVisibility(grant.isShown() ? View.GONE : View.VISIBLE);
            updateBadge();
        });
        View divider = new View(this);
        divider.setBackgroundColor(line);
        add(root,divider,13);
        divider.getLayoutParams().height = dp(1);
        editor(root,0,state);
        editor(root,1,state);
        button(root,"保存设置",v -> save(),true);
        if (Build.VERSION.SDK_INT >= 33) button(root,"添加到控制中心", v -> {
            getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this,DnsTile.class),"5GPN",Icon.createWithResource(this,getResources().getIdentifier("tile","drawable",getPackageName())),
                getMainExecutor(),result -> toast(result == 1 ? "已添加" : result == 2 ? "添加成功" : "请在控制中心编辑磁贴"));
        },false);
        text(root,"保存后，轻点磁贴切换 DNS，长按返回此页。",13,muted,14);
        iconPicker(root,mark);
        safe.setBackgroundColor(paper);
        hint = new TextView(this);
        hint.setVisibility(View.GONE);
        hint.setBackground(box(soft,14,line));
        hint.setTextColor(ink);
        hint.setTextSize(14);
        hint.setPadding(dp(14),dp(10),dp(14),dp(10));
        hint.setCompoundDrawablePadding(dp(9));
        hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        hp.setMargins(dp(12),0,dp(12),dp(20));
        safe.addView(hint,hp);
        setContentView(safe);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : light, light);
            safe.requestApplyInsets();
        }
    }

    // Keep .Setup as the original black launcher entry. The tile opens the
    // real activity directly, so neither alias controls access to settings.
    private ComponentName launcher(boolean white) {
        return new ComponentName(this,getPackageName() + (white ? ".WhiteIcon" : ".Setup"));
    }

    private boolean whiteActive() {
        return getPackageManager().getComponentEnabledSetting(launcher(true))
                == COMPONENT_ENABLED_STATE_ENABLED;
    }

    private void chooseIcon(boolean white) {
        PackageManager pm = getPackageManager();
        ComponentName next = launcher(white), previous = launcher(!white);
        int disable = white ? COMPONENT_ENABLED_STATE_DISABLED : COMPONENT_ENABLED_STATE_DEFAULT;
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(java.util.Arrays.asList(
                new ComponentEnabledSetting(previous,disable,DONT_KILL_APP),
                new ComponentEnabledSetting(next,COMPONENT_ENABLED_STATE_ENABLED,DONT_KILL_APP)));
        } else {
            // Enable first to retain a working launcher entry if interrupted.
            pm.setComponentEnabledSetting(next,COMPONENT_ENABLED_STATE_ENABLED,DONT_KILL_APP);
            pm.setComponentEnabledSetting(previous,disable,DONT_KILL_APP);
        }
    }

    private void paintIcon(ImageView icon, boolean white) {
        icon.setColorFilter(white ? 0xff000000 : 0xffffffff);
        icon.setBackground(box(white ? 0xffffffff : 0xff000000,10,line));
    }

    private void iconPicker(LinearLayout root, ImageView mark) {
        text(root,"桌面图标",16,ink,22).setTypeface(null,1);
        LinearLayout row = layout(root,true,10);
        Runnable refresh = () -> {
            boolean white = whiteActive();
            paintIcon(mark,white);
            for (int i=0;i<2;i++) {
                LinearLayout option = (LinearLayout)row.getChildAt(i);
                boolean selected = white == (i==1);
                option.setSelected(selected);
                option.setBackground(box(selected ? soft : paper,12,selected ? ink : line));
                ((TextView)option.getChildAt(2)).setText(selected ? "✓" : "");
            }
        };
        for (int i=0;i<2;i++) {
            boolean white = i==1;
            String label = white ? "白底黑字" : "黑底白字";
            LinearLayout item = layout(null,true,0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-2,1);
            if (white) lp.leftMargin = dp(10);
            row.addView(item,lp);
            item.setPadding(dp(10),dp(10),dp(10),dp(10));
            item.setMinimumHeight(dp(60));
            item.setContentDescription(label);
            ImageView preview = new ImageView(this);
            preview.setImageResource(getResources().getIdentifier("tile","drawable",getPackageName()));
            preview.setPadding(dp(7),dp(7),dp(7),dp(7));
            paintIcon(preview,white);
            item.addView(preview,dp(36),dp(36));
            TextView title = text(item,label,14,ink,0);
            title.setPadding(dp(8),0,0,0);
            title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
            text(item,"",15,ink,0).setLayoutParams(new LinearLayout.LayoutParams(dp(16),-2));
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                if (v.isSelected()) return;
                showDialog(new AlertDialog.Builder(this)
                    .setIcon(logo(white))
                    .setTitle("切换为" + label + "？")
                    .setMessage("确认后应用会退出，请从新图标重新打开。未保存的 DNS 修改将丢失。")
                    .setNegativeButton("取消",null)
                    .setPositiveButton("切换并退出",(dialog,id) -> {
                        iconAfterExit = white;
                        finishAndRemoveTask();
                    }));
            });
        }
        refresh.run();
    }

    @Override protected void onStop() {
        super.onStop();
        // Let the launcher finish the old task transition before changing aliases.
        if (iconAfterExit != null) {
            boolean white = iconAfterExit;
            iconAfterExit = null;
            try { chooseIcon(white); }
            catch (RuntimeException error) {
                getSharedPreferences("profiles",0).edit().putBoolean("iconFailed",true).apply();
            }
        }
    }

    private int logoId(boolean white) {
        return getResources().getIdentifier(white ? "logo_white" : "logo","drawable",getPackageName());
    }

    private Drawable logo(boolean white) {
        return getDrawable(logoId(white));
    }

    private void showDialog(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.getWindow().setBackgroundDrawable(new InsetDrawable(box(paper,20,line),dp(16)));
        dialog.show();
    }

    private void showGrant() {
        String command = "adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS";
        showDialog(new AlertDialog.Builder(this)
            .setTitle("用电脑授权")
            .setMessage("1. 手机开启 USB 调试，用数据线连接电脑，在手机上允许调试。\n\n2. 在装有 ADB 的电脑终端执行下方命令。\n\n" + command +
                    "\n\n3. 回到此页确认已授权，即可关闭 USB 调试。此权限也能修改其他系统设置。")
            .setNegativeButton("关闭",null)
            .setPositiveButton("复制授权命令",(d,i) -> getSystemService(ClipboardManager.class)
                    .setPrimaryClip(ClipData.newPlainText("ADB",command))));
    }

    private void updateBadge() {
        boolean ok = Profile.granted(this);
        if (ok) grant.setVisibility(View.GONE);
        if (!ok && !badge.isEnabled()) grant.setVisibility(View.VISIBLE);
        badge.setEnabled(!ok);
        badge.setText(ok ? "✓ 已授权" : grant.getVisibility()==View.VISIBLE ? "待授权  ▴" : "待授权  ▾");
    }

    @Override protected void onResume() {
        super.onResume();
        // Both launcher aliases and the tile open this same task.
        int iconId = logoId(whiteActive());
        String label = getTitle().toString();
        setTaskDescription(Build.VERSION.SDK_INT >= 33
                ? new ActivityManager.TaskDescription.Builder().setLabel(label).setIcon(iconId).build()
                : new ActivityManager.TaskDescription(label, iconId));
        updateBadge();
        status.setText("当前使用  ·  " + Profile.current(this).label());
        SharedPreferences prefs = getSharedPreferences("profiles",0);
        if (prefs.getBoolean("iconFailed",false)) {
            prefs.edit().remove("iconFailed").apply();
            toast("系统未完成图标切换，请重试");
        }
    }

    private final Runnable hideHint = () -> hint.setVisibility(View.GONE);
    private void toast(String message) {
        Drawable icon = logo(whiteActive());
        icon.setBounds(0,0,dp(26),dp(26));
        hint.setCompoundDrawablesRelative(icon,null,null,null);
        hint.setText(message);
        hint.setVisibility(View.VISIBLE);
        hint.removeCallbacks(hideHint);
        hint.postDelayed(hideHint,2300);
    }

    private void save() {
        SharedPreferences.Editor prefs = getSharedPreferences("profiles",0).edit();
        Profile[] p = new Profile[2];
        for (int i=0;i<2;i++) {
            p[i] = new Profile(modes[i],names[i].getText().toString());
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
