package com.layaranak.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Semua pilihan peluncuran berasal dari Android, bukan URL atau paket kiriman WebView. */
final class PusatTV {
    static final int WATCH = 730, APPROVE = 731;
    private final Activity tv;
    private final PackageManager pm;
    private final SharedPreferences prefs;
    private final ComponentName home;
    private final Core core;
    final MediaLokal media;
    private AlertDialog panel;
    private int pending;
    boolean selecting() { return pending != 0; }
    void abandonPicker() { pending = 0; }
    private static final String FILES = "files";
    private static final String GOOGLE = "com.google.android.apps.tv.launcherx";
    private static final String MANAGER = "dev.dworks.apps.anexplorer.free";
    private static final String PLAYER = "com.mediatek.wwtv.mediaplayer";

    PusatTV(Activity tv, Core core, Runnable finished) {
        this.tv = tv;
        this.core = core;
        pm = tv.getPackageManager();
        prefs = tv.getSharedPreferences("pusat_tv", Activity.MODE_PRIVATE);
        home = new ComponentName(tv, BerandaTV.class);
        media = new MediaLokal(tv, core, finished);
    }
    private void note(String text) { Toast.makeText(tv, text, Toast.LENGTH_LONG).show(); }
    void close() {
        if (panel != null) { panel.dismiss(); panel = null; }
        media.close();
    }
    private boolean allowed() {
        if (!core.sleeping() && core.left() != 0) return true;
        note("Waktu menonton sudah habis.");
        return false;
    }
    private void list(String title, List<String> rows, List<Runnable> actions, Runnable back) {
        close();
        AlertDialog.Builder b = new AlertDialog.Builder(tv, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(title).setItems(rows.toArray(new String[0]), (d,n) -> actions.get(n).run())
            .setNegativeButton("Kembali", (d,n) -> { if (back != null) back.run(); });
        if (back != null) b.setOnCancelListener(d -> back.run());
        panel = b.show();
        android.widget.ListView items = panel.getListView();
        items.setBackgroundColor(0xff00205e);
        items.setDivider(new android.graphics.drawable.ColorDrawable(0xff25488a));
        items.setDividerHeight(1);
        items.setSelector(new android.graphics.drawable.ColorDrawable(0xff125fbf));
        items.setSelection(0);
        items.requestFocus();
    }
    private void show(String title, Runnable back, Object... entries) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (int i=0;i<entries.length;i+=2) {
            labels.add((String)entries[i]);
            actions.add((Runnable)entries[i+1]);
        }
        list(title,labels,actions,back);
    }
    private void confirm(String title, String message, Runnable yes, Runnable back) {
        close();
        panel = new AlertDialog.Builder(tv).setTitle(title).setMessage(message)
            .setPositiveButton("Lanjutkan", (d,n) -> yes.run())
            .setNegativeButton("Batal", (d,n) -> back.run()).setOnCancelListener(d -> back.run()).show();
    }
    private boolean launch(Intent i) {
        if (i == null) return false;
        try { tv.startActivity(i); return true; }
        catch (RuntimeException denied) { return false; }
    }
    private void open(Intent i) {
        if (!launch(i)) note("Pilihan ini tidak tersedia di TV. Coba tombol Input atau Setelan pada remote.");
    }
    private Intent app(String name) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(name);
        return i != null ? i : pm.getLaunchIntentForPackage(name);
    }
    private boolean settingsPackage(String p) {
        return p.equals(MANAGER) || p.equals(PLAYER) || p.equals(GOOGLE)
            || p.equals("com.android.documentsui") || p.equals("com.google.android.documentsui")
            || p.contains("settings") || p.equals("com.mediatek.wwtv.tvcenter")
            || p.equals("com.android.vending") || p.contains("packageinstaller");
    }
    void parent() {
        show("TV  /  Orang tua", null,
            "Aplikasi & izin anak", (Runnable)() -> apps(true),
            "Video USB & penyimpanan", (Runnable)this::files,
            "Pengelola berkas", (Runnable)() -> {
                if (!launch(app(MANAGER)) && !launch(new Intent("android.provider.action.BROWSE").setType("vnd.android.document/directory")))
                    note("Pengelola berkas tidak ditemukan. Coba Video USB.");
            },
            "HDMI & siaran TV", (Runnable)() -> inputs(true),
            "Beranda & Google TV", (Runnable)this::launcher,
            "Setelan TV", (Runnable)() -> open(new Intent(Settings.ACTION_SETTINGS)));
    }
    void child() {
        if (!allowed()) return;
        show("TV  /  Pilihan orang tua", null,
            "Aplikasi favorit", (Runnable)() -> apps(false),
            "Video lokal", (Runnable)() -> saved(false),
            "HDMI & siaran TV", (Runnable)() -> inputs(false));
    }
    private void items(String title, List<Entry> all, boolean admin, Runnable again) {
        List<String> rows = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        Runnable back = admin ? this::parent : this::child;
        for (Entry e : all) {
            boolean approved = prefs.getBoolean(e.key,false);
            if (!admin && !approved) continue;
            rows.add((approved && admin ? "★  " : "")+e.name);
            actions.add(() -> {
                if (!admin) {
                    if (prefs.getBoolean(e.key,false) && allowed()) open(e.intent);
                    return;
                }
                show(e.name, again, "Buka sekarang", (Runnable)() -> open(e.intent),
                    approved ? "Cabut izin anak" : "Izinkan untuk anak", (Runnable)() -> {
                        Runnable toggle = () -> { prefs.edit().putBoolean(e.key,!approved).apply(); again.run(); };
                        if (approved) toggle.run();
                        else confirm("Izinkan "+e.name+"?", "Anak dapat membuka seluruh isi pilihan ini. Batas waktu KanalKu tidak berlaku setelah berpindah ke aplikasi atau input lain.",toggle,again);
                    });
            });
        }
        if (rows.isEmpty()) { rows.add(admin ? "Tidak tersedia pada TV ini" : "Belum ada pilihan yang diizinkan"); actions.add(back); }
        list(title,rows,actions,back);
    }
    private static final class Entry {
        final String key, name;
        final Intent intent;
        Entry(String key, String name, Intent intent) { this.key=key; this.name=name; this.intent=intent; }
    }
    private void apps(boolean admin) {
        Set<String> seen = new HashSet<>();
        List<Entry> entries = new ArrayList<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(cat);
            for (ResolveInfo r : pm.queryIntentActivities(query,0)) {
                String p = r.activityInfo.packageName;
                if (!r.activityInfo.exported || p.equals(tv.getPackageName()) || settingsPackage(p) || !seen.add(p)) continue;
                Intent i = new Intent(query).setClassName(p,r.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                entries.add(new Entry("app:"+p,String.valueOf(r.loadLabel(pm)),i));
            }
        }
        Collections.sort(entries,(a,b)->a.name.compareToIgnoreCase(b.name));
        items(admin ? "Aplikasi  /  ★ Diizinkan untuk anak" : "Aplikasi favorit",entries,admin,()->apps(admin));
    }
    private void inputs(boolean admin) {
        List<Entry> entries = new ArrayList<>();
        Intent live = new Intent(Intent.ACTION_VIEW,TvContract.Channels.CONTENT_URI);
        if (live.resolveActivity(pm) != null) entries.add(new Entry("live","Siaran TV",live));
        try {
            TvInputManager m=(TvInputManager)tv.getSystemService(Activity.TV_INPUT_SERVICE);
            if (m != null) for (TvInputInfo input : m.getTvInputList()) {
                if (input.getType() != TvInputInfo.TYPE_HDMI) continue;
                String id = input.getId();
                CharSequence label=input.loadLabel(tv);
                entries.add(new Entry("hdmi:"+id,label==null?"HDMI":label.toString(),
                    new Intent(Intent.ACTION_VIEW,TvContract.buildChannelUriForPassthroughInput(id))));
            }
        } catch (RuntimeException ignored) { note("TV membatasi akses input. Gunakan tombol Input pada remote."); }
        if (admin && entries.isEmpty()) { note("Gunakan tombol Input pada remote TV."); return; }
        items("Sumber TV",entries,admin,()->inputs(admin));
    }
    private void files() {
        show("USB & penyimpanan",this::parent,
            "Putar satu video", (Runnable)() -> pick(WATCH),
            "Pilih video untuk anak", (Runnable)() -> confirm("Tambahkan video?",
                "Pilih satu berkas yang boleh dibuka anak. Nama dan izin baca disimpan di TV. Video tidak disalin.",()->pick(APPROVE),this::files),
            "Kelola video anak", (Runnable)() -> saved(true),
            "Pemutar bawaan TCL", (Runnable)() -> {
                if (!launch(app(PLAYER))) note("Pemutar tidak menyediakan pintasan. Coba Putar satu video.");
            });
    }
    private void pick(int request) {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        pending = request;
        try { tv.startActivityForResult(pick,request); }
        catch (RuntimeException ex) {
            if (request == WATCH) {
                try {
                    Intent fallback = new Intent(Intent.ACTION_GET_CONTENT).setType("video/*")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    tv.startActivityForResult(fallback, WATCH);
                    return;
                } catch (RuntimeException missing) { /* lanjutkan dengan petunjuk */ }
            }
            pending = 0;
            note("Pemilih berkas Android tidak tersedia. Coba pemutar bawaan atau pengelola berkas.");
        }
    }
    void picked(int request, int result, Intent data) {
        if (request == 732) {
            if (result == Activity.RESULT_OK) note("KanalKu dipilih sebagai Home. Tekan Home untuk menguji.");
            else note("Home belum diganti. Beranda lama tetap tersedia.");
            return;
        }
        if (pending == 0 || request != pending) return;
        pending = 0;
        if (result != Activity.RESULT_OK || data == null) return;
        Uri uri=data.getData();
        if (uri == null || !"content".equals(uri.getScheme()) || uri.getAuthority()==null
              || uri.getAuthority().equals(tv.getPackageName()+".apk")) { note("Berkas tidak valid."); return; }
        try {
            String mime=tv.getContentResolver().getType(uri);
            if (mime == null || !mime.startsWith("video/")) { note("Pilih berkas video."); return; }
            if (request == WATCH) { media.open(uri); return; }
            String name="Video lokal";
            try (Cursor cursor=tv.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                if (cursor != null && cursor.moveToFirst() && cursor.getString(0)!=null) name=cursor.getString(0);
            }
            tv.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Set<String> files=new HashSet<>(prefs.getStringSet(FILES,Collections.emptySet()));
            files.add(uri.toString());
            prefs.edit().putStringSet(FILES,files).putString(uri.toString(),name).apply();
            note("Video anak ditambahkan. Buka TV Saya dari beranda.");
        } catch (RuntimeException error) { note("Izin berkas tidak tersedia. Coba USB atau pilih Putar satu video."); }
    }
    private void saved(boolean admin) {
        List<String> rows=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        Runnable back=admin?this::files:this::child;
        for (String key : prefs.getStringSet(FILES,Collections.emptySet())) {
            Uri uri=Uri.parse(key);
            String name=prefs.getString(key,"Video lokal");
            rows.add(name);
            Runnable play=()->{if (prefs.getStringSet(FILES,Collections.emptySet()).contains(key) && allowed()) media.open(uri);};
            if (!admin) actions.add(play);
            else actions.add(()->show(name,()->saved(true),"Putar",play,"Cabut izin untuk video ini",(Runnable)()->{
                Set<String> files=new HashSet<>(prefs.getStringSet(FILES,Collections.emptySet()));
                files.remove(key);
                prefs.edit().putStringSet(FILES,files).remove(key).apply();
                try { tv.getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                catch (RuntimeException ignored) { /* berkas dilepas */ }
                saved(true);
            }));
        }
        if (rows.isEmpty()) { rows.add("Belum ada video pilihan orang tua"); actions.add(back); }
        list("Video anak  /  Sambungkan USB yang sama",rows,actions,back);
    }
    private void launcher() {
        show("Beranda TV",this::parent,
            "Jadikan KanalKu pilihan Home", (Runnable)() -> confirm("Gunakan KanalKu sebagai Home?",
               "Android akan meminta Anda memilih beranda. Google TV tetap terpasang. Pada beberapa TV pilihan ini dibatasi.",this::requestHome,this::launcher),
            "Buka Google TV", (Runnable)() -> open(otherHome()),
            "Kembalikan beranda bawaan", (Runnable)() -> confirm("Kembali ke beranda bawaan?",
               "KanalKu tetap tersedia melalui daftar aplikasi.",this::restoreHome,this::launcher));
    }
    private Intent otherHome() {
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent fallback=null;
        for (ResolveInfo r : pm.queryIntentActivities(query,PackageManager.MATCH_DEFAULT_ONLY)) {
            String p=r.activityInfo.packageName;
            if (tv.getPackageName().equals(p) || !r.activityInfo.exported || "android".equals(p)) continue;
            Intent target=new Intent(query).setClassName(p,r.activityInfo.name);
            if (GOOGLE.equals(p)) return target;
            if ((r.activityInfo.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0) fallback=target;
        }
        return fallback;
    }
    private void requestHome() {
        if (otherHome()==null) { note("Beranda bawaan tidak terdeteksi. Tidak ada perubahan."); return; }
        try {
            pm.setComponentEnabledSetting(home,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
            if (Build.VERSION.SDK_INT>=29) {
                RoleManager roles=tv.getSystemService(RoleManager.class);
                if (roles!=null && roles.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (roles.isRoleHeld(RoleManager.ROLE_HOME)) { note("KanalKu sudah menjadi beranda."); return; }
                    try {
                        tv.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 732);
                        return;
                    } catch (RuntimeException unsupported) { /* buka setelan Home */ }
                }
            }
            if (!launch(new Intent(Settings.ACTION_HOME_SETTINGS))) note("Tekan Home untuk memilih. TV mungkin membatasi pergantian beranda.");
        } catch (RuntimeException e) { note("TV membatasi perubahan beranda."); }
    }
    void restoreHome() {
        Intent previous=otherHome();
        if (previous==null) { open(new Intent(Settings.ACTION_HOME_SETTINGS)); return; }
        try {
            pm.setComponentEnabledSetting(home,PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
            if (!launch(previous)) open(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException e) { note("Pilih beranda di Setelan TV."); }
    }
}
