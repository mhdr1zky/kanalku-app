package id.litehome.launcher;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.tv.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;

public final class Main extends Activity {
    static final int MINT=0xff70efce, WHITE=0xfff4f9ff, MUTED=0xffaec3d6, INK=0xff102639;
    static final String GOOGLE="com.google.android.apps.tv.launcherx";
    PackageManager pm;
    SharedPreferences prefs;

    ScrollView page;
    LinearLayout body;
    TextView date;
    String selected="";
    String snapshot="";
    Dialog movie;
    VideoView video;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable calendar=new Runnable(){
        public void run(){
            date.setText(new SimpleDateFormat("EEEE, d MMMM yyyy",new Locale("id","ID")).format(new Date()));
            handler.postDelayed(this,60000);
        }
    };
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void note(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    LinearLayout layout(boolean row){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    TextView label(String title,int size,int color){
        TextView t=new TextView(this);
        t.setText(title);t.setTextSize(size);t.setTextColor(color);
        t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }
    LinearLayout.LayoutParams cell(int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),1);
        p.setMargins(dp(4),dp(4),dp(4),dp(4));
        return p;
    }
    GradientDrawable shape(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;
    }
    // Draw only visible app icons. Retain a bounded thumbnail, never the source drawable.
    final class TileIcon extends ImageView {
        final ResolveInfo source;
        final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG);
        Bitmap thumb;
        TileIcon(ResolveInfo r){super(Main.this);source=r;}
        @Override protected void onDraw(Canvas canvas){
            int edge=Math.min(64,Math.min(getWidth(),getHeight()));
            if(edge<1)return;
            if(thumb==null){
                Drawable d;
                try{d=source.loadIcon(pm);}catch(RuntimeException ex){d=null;}
                if(d==null)d=pm.getDefaultActivityIcon();
                thumb=Bitmap.createBitmap(edge,edge,Bitmap.Config.ARGB_8888);
                Canvas dst=new Canvas(thumb);
                Rect old=d.copyBounds();
                try{d.setBounds(0,0,edge,edge);d.draw(dst);}
                catch(RuntimeException error){dst.drawColor(MINT);}
                finally{d.setBounds(old);}
            }
            canvas.save();
            canvas.scale(getWidth()/(float)thumb.getWidth(),getHeight()/(float)thumb.getHeight());
            canvas.drawBitmap(thumb,0f,0f,brush);
            canvas.restore();
        }
        @Override protected void onDetachedFromWindow(){thumb=null;super.onDetachedFromWindow();}
    }
    void dropIcons(View view){
        if(view instanceof TileIcon){
            ((TileIcon)view).thumb=null;
            view.invalidate();
        }else if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)dropIcons(group.getChildAt(i));
        }
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(body!=null&&level>=TRIM_MEMORY_UI_HIDDEN)dropIcons(body);
    }
    void button(LinearLayout row,String title,String id,ResolveInfo info,Runnable action){
        boolean app=info!=null;
        LinearLayout tile=layout(false);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(5),0,dp(5),0);
        if(app){
            ImageView image=new TileIcon(info);
            tile.addView(image,dp(40),dp(40));
        }
        TextView name=label(title,app?13:14,WHITE);
        name.setGravity(Gravity.CENTER);
        name.setTypeface(Typeface.create("sans-serif-medium",0));
        tile.addView(name,-1,dp(26));
        int normal=app?0xff1c3147:0xff18505d;
        tile.setBackground(shape(normal));
        tile.setFocusable(true);tile.setClickable(true);
        tile.setOnFocusChangeListener((v,focus)->{
            if(focus) selected=id;
            v.setBackground(shape(focus?MINT:normal));
            name.setTextColor(focus?INK:WHITE);
        });
        tile.setOnClickListener(v->action.run());
        tile.setTag(id);
        row.addView(tile,cell(app?89:46));
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        pm=getPackageManager();prefs=getSharedPreferences("lite",0);

        page=new ScrollView(this);
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff123447,0xff0b1526,0xff101c33}));
        page.setVerticalScrollBarEnabled(false);
        body=layout(false);body.setGravity(Gravity.TOP);
        body.setPadding(dp(30),dp(16),dp(30),dp(26));
        page.addView(body,-1,-2);setContentView(page);
        if(state!=null) selected=state.getString("selected","");
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("selected",selected);super.onSaveInstanceState(b);}
    @Override protected void onResume(){
        super.onResume();refresh();handler.removeCallbacks(calendar);calendar.run();
    }
    @Override protected void onStop(){handler.removeCallbacks(calendar);stopMovie();super.onStop();}
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);stopMovie();top();
    }
    void top(){
        View first=body.findViewWithTag("usb");
        if(first!=null) first.requestFocus();
        page.scrollTo(0,0);
    }
    @Override public void onBackPressed(){
        if(!"usb".equals(selected)||page.getScrollY()>0){top();return;}
        ResolveInfo r=pm.resolveActivity(homeIntent(),PackageManager.MATCH_DEFAULT_ONLY);
        if(r==null||!getPackageName().equals(r.activityInfo.packageName))finish();
    }
    void section(String title){
        TextView t=label(title,13,MUTED);t.setLetterSpacing(.08f);
        t.setPadding(dp(5),dp(8),0,0);body.addView(t,-1,dp(34));
    }
    static final class Entry{
        String pkg,title;ResolveInfo info;Intent launch;
    }
    void refresh(){
        Map<String,Entry> apps=new LinkedHashMap<>();
        StringBuilder sig=new StringBuilder("grid");
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
            Intent q=new Intent(Intent.ACTION_MAIN).addCategory(category);
            for(ResolveInfo r:pm.queryIntentActivities(q,0)){
                ActivityInfo a=r.activityInfo;
                String pkg=a.packageName;
                if(pkg.equals("id.litehome.tv")||!a.exported||pkg.equals(getPackageName())||pkg.equals(GOOGLE)||apps.containsKey(pkg))continue;
                Entry e=new Entry();e.pkg=pkg;e.title=r.loadLabel(pm).toString();e.info=r;
                e.launch=new Intent(q).setClassName(pkg,a.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                apps.put(pkg,e);sig.append(pkg).append(a.name).append(e.title).append(a.applicationInfo.sourceDir);
            }
        }
        Set<String> fav=prefs.getStringSet("fav",Collections.emptySet());
        sig.append(fav);
        if(sig.toString().equals(snapshot))return;
        snapshot=sig.toString();
        String focus=selected;
        body.removeAllViews();
        LinearLayout head=layout(true);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.icon);
        head.addView(logo,dp(48),dp(48));
        LinearLayout brand=layout(false);
        brand.setPadding(dp(10),0,0,0);
        TextView name=label("LiteHome TV 1.1",23,WHITE);name.setTypeface(Typeface.DEFAULT_BOLD);
        brand.addView(name);date=label("",13,MUTED);brand.addView(date);
        head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextClock clock=new TextClock(this);clock.setFormat12Hour("HH:mm");clock.setFormat24Hour("HH:mm");
        clock.setTextColor(MINT);clock.setTextSize(33);
        head.addView(clock);body.addView(head,-1,dp(68));
        LinearLayout bar=layout(true);body.addView(bar);
        button(bar,"Video USB","usb",null,this::usb);
        button(bar,"HDMI & TV","hdmi",null,this::inputs);
        button(bar,"Setelan","settings",null,()->open(new Intent(Settings.ACTION_SETTINGS)));
        button(bar,"Beranda","home",null,this::homeMenu);
        List<Entry> list=new ArrayList<>(apps.values());
        Collections.sort(list,(a,b)->a.title.compareToIgnoreCase(b.title));
        int cols=getResources().getConfiguration().screenWidthDp>=850?6:4;
        for(boolean pinned:new boolean[]{true,false}){
            int count=0;LinearLayout line=null;
            for(Entry e:list){
                if(pinned!=fav.contains(e.pkg))continue;
                if(count==0)section(pinned?"FAVORIT":"APLIKASI");
                if(count%cols==0){line=layout(true);body.addView(line);}
                button(line,e.title,e.pkg,e.info,()->open(e.launch));
                line.getChildAt(line.getChildCount()-1).setOnLongClickListener(v->{
                    Set<String> update=new HashSet<>(fav);
                    if(pinned)update.remove(e.pkg);else update.add(e.pkg);
                    prefs.edit().putStringSet("fav",update).apply();
                    note(pinned?"Dihapus dari favorit":"Ditambahkan ke favorit");
                    page.post(()->{refresh();handler.removeCallbacks(calendar);calendar.run();});
                    return true;
                });
                count++;
            }
            while(count%cols!=0){line.addView(new Space(this),cell(89));count++;}
        }
        TextView help=label("OK untuk membuka     •     Tahan OK untuk mengatur favorit",13,MUTED);
        help.setGravity(Gravity.CENTER);body.addView(help,-1,dp(42));
        View target=body.findViewWithTag(focus);
        if(target==null)target=body.findViewWithTag(apps.containsKey("com.layaranak.tv")?"com.layaranak.tv":"usb");
        target.requestFocus();
    }
    boolean launch(Intent i){
        if(i==null)return false;
        try{startActivity(i);return true;}catch(RuntimeException e){return false;}
    }
    void open(Intent i){if(!launch(i))note("Tidak tersedia di TV ini.");}
    boolean app(String pkg){
        return launch(pm.getLeanbackLaunchIntentForPackage(pkg))||launch(pm.getLaunchIntentForPackage(pkg));
    }
    void menu(String title,String[] names,Runnable... actions){
        new AlertDialog.Builder(this).setTitle(title).setItems(names,(d,n)->actions[n].run())
            .setNegativeButton("Kembali",null).show();
    }
    Intent homeIntent(){return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    Intent systemHome(){
        Intent fallback=null;
        for(ResolveInfo r:pm.queryIntentActivities(homeIntent(),PackageManager.MATCH_DEFAULT_ONLY)){
            ActivityInfo a=r.activityInfo;
            if(a.packageName.equals("id.litehome.tv")||!a.exported||a.packageName.equals(getPackageName())||a.packageName.equals("android"))continue;
            Intent i=homeIntent().setClassName(a.packageName,a.name);
            if(GOOGLE.equals(a.packageName))return i;
            if(a.packageName.contains("factory")||a.packageName.contains("setup")||a.packageName.contains("settings"))continue;
            if((a.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0)fallback=i;
        }
        return fallback;
    }
    void status(){
        ResolveInfo r=pm.resolveActivity(homeIntent(),PackageManager.MATCH_DEFAULT_ONLY);
        String pkg=r==null?"":r.activityInfo.packageName;
        boolean mine=getPackageName().equals(pkg);
        String title=mine?"LiteHome 1.1 aktif":GOOGLE.equals(pkg)?"Google TV aktif":"Pilihan Home sistem";
        new AlertDialog.Builder(this).setTitle(title)
            .setMessage(pkg.isEmpty()||"android".equals(pkg)?"Belum ada pilihan tetap.":pkg)
            .setPositiveButton("Tutup",null).show();
    }
    void homeMenu(){
        menu("Beranda TV",new String[]{"Cek launcher aktif","Buka beranda bawaan","Jadikan LiteHome pilihan Home","Pilih ulang beranda bawaan"},
            this::status,()->open(systemHome()),()->changeHome(true),()->changeHome(false));
    }
    void changeHome(boolean enable){
        Intent old=systemHome();
        if(old==null){note("Beranda bawaan tidak terdeteksi. Tidak ada perubahan.");return;}
        try{
            if(!enable){
                if(!launch(new Intent(Settings.ACTION_HOME_SETTINGS))){
                    open(old);
                    note("Beranda bawaan dibuka sekali. Gunakan ADB untuk mengganti Home jika perlu.");
                }else note("Pilih Google TV untuk memulihkan beranda.");
                return;
            }
            if(Build.VERSION.SDK_INT>=29){
                RoleManager roles=getSystemService(RoleManager.class);
                if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_HOME)){
                    if(roles.isRoleHeld(RoleManager.ROLE_HOME)){note("LiteHome sudah menjadi beranda.");return;}
                    if(launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME)))return;
                }
            }
            if(!launch(new Intent(Settings.ACTION_HOME_SETTINGS)))note("Tekan Home. Pemilihan beranda mungkin dibatasi TV.");
        }catch(RuntimeException error){note("TV membatasi pengaturan Home.");}
    }
    void inputs(){
        List<String> labels=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        labels.add("Siaran TV");actions.add(()->open(new Intent(Intent.ACTION_VIEW,TvContract.Channels.CONTENT_URI)));
        try{
            TvInputManager m=(TvInputManager)getSystemService(TV_INPUT_SERVICE);
            for(TvInputInfo input:m.getTvInputList()){
                if(input.getType()!=TvInputInfo.TYPE_HDMI)continue;
                CharSequence label=input.loadLabel(this);
                labels.add(label==null?"HDMI "+labels.size():label.toString());
                actions.add(()->open(new Intent(Intent.ACTION_VIEW,TvContract.buildChannelUriForPassthroughInput(input.getId()))));
            }
        }catch(RuntimeException ignored){}
        if(labels.size()==1)note("Untuk HDMI gunakan tombol Input di remote.");
        menu("Pilih sumber",labels.toArray(new String[0]),actions.toArray(new Runnable[0]));
    }
    void usb(){
        menu("USB & penyimpanan",new String[]{"Pilih dan putar video","Pengelola berkas","Pemutar TV"},
            this::pick,()->{if(!app("dev.dworks.apps.anexplorer.free")&&!launch(new Intent("android.provider.action.BROWSE").setType("vnd.android.document/directory")))note("Pengelola berkas tidak tersedia.");},
            ()->{if(!app("com.mediatek.wwtv.mediaplayer"))note("Coba pengelola berkas.");});
    }
    void pick(){
        for(String a:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT}){
            try{
                startActivityForResult(new Intent(a).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),10);
                return;
            }catch(RuntimeException ignored){}
        }
        note("Pemilih video tidak tersedia. Coba pengelola berkas.");
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=10||result!=RESULT_OK||data==null)return;
        Uri u=data.getData();
        if(u==null||!"content".equals(u.getScheme())){note("Berkas tidak didukung.");return;}
        stopMovie();
        movie=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(Color.BLACK);
        VideoView v=new VideoView(this);video=v;
        frame.addView(v,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        movie.setContentView(frame);movie.setOnCancelListener(d->stopMovie());
        movie.setOnKeyListener((d,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN)return false;
            switch(key){
                case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    if(event.getRepeatCount()==0){if(v.isPlaying())v.pause();else v.start();}return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if(v.getDuration()>0)v.seekTo(Math.max(0,Math.min(v.getDuration(),v.getCurrentPosition()+(key==KeyEvent.KEYCODE_DPAD_LEFT?-10000:10000))));
                    return true;
                case KeyEvent.KEYCODE_MEDIA_STOP:stopMovie();return true;
            }
            return false;
        });
        v.setOnCompletionListener(mp->{if(video==v)stopMovie();});
        v.setOnErrorListener((mp,w,e)->{if(video==v){note("Periksa USB dan format video.");stopMovie();}return true;});
        movie.show();movie.getWindow().setLayout(-1,-1);
        try{v.setVideoURI(u);v.start();}catch(RuntimeException e){stopMovie();note("Tidak bisa membaca video.");}
    }
    void stopMovie(){
        if(movie==null)return;
        Dialog d=movie;VideoView v=video;movie=null;video=null;
        v.stopPlayback();d.dismiss();
    }
}
