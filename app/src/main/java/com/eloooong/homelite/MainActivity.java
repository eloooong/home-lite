package com.eloooong.homelite;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.tv.*;
import android.os.*;
import android.provider.Settings;
import android.net.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class MainActivity extends Activity {
    final List<ResolveInfo> apps = new ArrayList<>();
    final List<View> cards = new ArrayList<>();
    final Handler handler = new Handler(Looper.getMainLooper());
    FrameLayout root, grid;
    TextView greeting, ram, wifi, inputs, settings, clear;
    View tray;
    Surface traySurface;
    FocusLens lens;
    Bitmap backdrop;
    Typeface outfit;
    int width, height, columns, page;
    float scale;
    boolean compact;
    boolean inForeground;
    String rememberedPackage;
    final String[] favorites = {"com.netflix.ninja", "com.google.android.youtube.tv", "com.spotify.tv.android", "com.android.vending"};
    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!inForeground) return;
            refreshStatus();
            handler.postDelayed(this, 60000);
        }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().getDecorView().setSystemUiVisibility(5894);
        android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        compact = width < height * 1.18f;
        scale = compact ? Math.min(width / 525f, height / 736f) : Math.min(width / 1280f, height / 720f);
        columns = compact ? 2 : 4;
        outfit = Typeface.createFromAsset(getAssets(), "outfit.ttf");
        root = new FrameLayout(this);
        root.setBackgroundColor(0xff100718);
        root.setClipChildren(false);
        setContentView(root);
        wallpaper();
        createHeader();
        grid = new FrameLayout(this);
        grid.setClipChildren(false);
        root.addView(grid, new FrameLayout.LayoutParams(-1,-1));
        // Header and grid overlap in the root, but only their buttons take focus.
        tray = new View(this);
        tray.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        traySurface = new Surface(this, tray, false, true);
        tray.setBackground(traySurface);
        grid.addView(tray, new FrameLayout.LayoutParams(1,1));
        refreshApps();
    }

    @Override protected void onResume() {
        super.onResume();
        inForeground = true;
        refreshApps();
        handler.removeCallbacks(tick);
        tick.run();
    }

    @Override protected void onPause() {
        inForeground = false;
        handler.removeCallbacks(tick);
        View focused = getCurrentFocus();
        if (focused != null && focused.getTag() instanceof String) rememberedPackage = (String)focused.getTag();
        super.onPause();
    }

    int px(float value) { return Math.round(value * scale); }

    private void wallpaper() {
        try (InputStream source = getAssets().open("aurora.png")) {
            Bitmap image = BitmapFactory.decodeStream(source);
            BitmapDrawable drawable = new BitmapDrawable(getResources(), image);
            drawable.setGravity(Gravity.FILL);
            drawable.setFilterBitmap(true);
            root.setBackground(drawable);
            Bitmap small = Bitmap.createScaledBitmap(image, 140, 79, true);
            backdrop = Bitmap.createScaledBitmap(small, 53, 30, true);
        } catch (IOException e) { android.util.Log.w("HomeLite","Wallpaper unavailable",e); }
    }

    private TextView text(String content, int size) {
        TextView view = new TextView(this);
        type(view, size);
        view.setText(content);
        return view;
    }

    private void type(TextView view, int size) {
        view.setTypeface(outfit);
        view.setFontVariationSettings("'wght' 450");
        view.setTextColor(Color.WHITE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        view.setIncludeFontPadding(false);
        view.setSingleLine(true);
    }

    private void place(FrameLayout parent, View view, int x, int y, int w, int h) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w,h);
        params.leftMargin=x; params.topMargin=y;
        parent.addView(view,params);
    }

    private void createHeader() {
        int margin=compact ? px(26) : Math.round(width * .055f);
        int top=compact ? px(25) : px(46);
        int leftWidth=compact ? width-2*margin : width/2;
        LinearLayout clockBlock = new LinearLayout(this);
        clockBlock.setOrientation(LinearLayout.VERTICAL);
        if (compact) clockBlock.setGravity(Gravity.CENTER_HORIZONTAL);
        place(root,clockBlock,margin,top,leftWidth,-2);
        greeting=text("Good evening",24);
        clockBlock.addView(greeting);
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        clockBlock.addView(row);
        TextClock clock=new TextClock(this);
        type(clock,82); clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));
        clock.setFormat12Hour("h:mm"); clock.setFormat24Hour("HH:mm");
        row.addView(clock);
        TextClock period=new TextClock(this);
        type(period,28); period.setFormat12Hour(" a"); period.setFormat24Hour("");
        LinearLayout.LayoutParams periodParams=new LinearLayout.LayoutParams(-2,-2);
        periodParams.gravity=Gravity.BOTTOM; periodParams.bottomMargin=px(10);
        row.addView(period,periodParams);
        TextClock date=new TextClock(this);
        type(date,24); date.setFormat12Hour("EEEE, d MMMM"); date.setFormat24Hour("EEEE, d MMMM");
        clockBlock.addView(date);

        LinearLayout toolbar=new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER);
        toolbar.setBackground(new Surface(this,toolbar,true,false));
        toolbar.setPadding(px(4),px(4),px(4),px(4));
        int barWidth=px(compact ? 462 : 484);
        int barHeight=px(compact ? 78 : 64);
        int barX=compact ? (width-barWidth)/2 : width-margin-barWidth;
        int barY=compact ? px(186) : px(56);
        place(root,toolbar,barX,barY,barWidth,barHeight);
        inputs=button("Inputs",R.drawable.ic_input,this::showInputs,false);
        wifi=button("Wi-Fi",R.drawable.ic_wifi,()->open(new Intent(Settings.ACTION_WIFI_SETTINGS)),false);
        settings=button("Settings",R.drawable.ic_settings,()->open(new Intent(Settings.ACTION_SETTINGS)),false);
        for (TextView button : Arrays.asList(inputs,wifi,settings)) toolbar.addView(button,new LinearLayout.LayoutParams(0,-1,1));
        settings.setOnLongClickListener(v->{showLibrary();return true;});
        int clearWidth=px(192);
        int clearX=compact ? (width-clearWidth)/2 : width-margin-clearWidth;
        int clearY=barY+barHeight+px(compact ? 36 : 15);
        ram=text("",19); ram.setGravity(compact ? Gravity.CENTER : Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        if(compact) place(root,ram,margin,barY+barHeight+px(8),width-2*margin,px(25));
        else place(root,ram,clearX-px(260),clearY,px(240),px(56));
        clear=button("Clear apps",R.drawable.ic_clear_apps,this::clearApps,true);
        place(root,clear,clearX,clearY,clearWidth,px(56));
        inputs.setNextFocusRightId(wifi.getId());
        wifi.setNextFocusLeftId(inputs.getId()); wifi.setNextFocusRightId(settings.getId());
        settings.setNextFocusLeftId(wifi.getId());
        for(TextView control: Arrays.asList(inputs,wifi,settings)) control.setNextFocusDownId(clear.getId());
        clear.setNextFocusUpId(settings.getId());
    }

    private TextView button(String title,int iconId,Runnable action,boolean separate) {
        TextView button=text(title,compact ? 19 : 20);
        button.setId(View.generateViewId());
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true); button.setClickable(true);
        button.setOnClickListener(v->action.run());
        Drawable icon=getDrawable(iconId).mutate();
        int iconHeight=px(32);
        int iconWidth=Math.round((float)iconHeight*icon.getIntrinsicWidth()/icon.getIntrinsicHeight());
        icon.setBounds(0,0,iconWidth,iconHeight);
        button.setCompoundDrawablesRelative(icon,null,null,null);
        button.setCompoundDrawablePadding(px(9));
        button.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int gap=(r-l-iconWidth-button.getCompoundDrawablePadding()-(int)Math.ceil(button.getPaint().measureText(title)))/2;
            button.setPadding(Math.max(px(4),gap),0,Math.max(px(4),gap),0);
        });
        GradientDrawable active=new GradientDrawable();
        active.setColor(0xfff6f6fb); active.setCornerRadius(px(40));
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},active);
        bg.addState(new int[]{},separate ? new Surface(this,button,false,false) : new ColorDrawable(0));
        button.setBackground(bg);
        android.content.res.ColorStateList ink=new android.content.res.ColorStateList(
            new int[][]{{android.R.attr.state_focused},{}},new int[]{0xff191520,Color.WHITE});
        button.setTextColor(ink); button.setCompoundDrawableTintList(ink);
        return button;
    }

    private void refreshStatus() {
        int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greeting.setText(hour<12 ? "Good morning" : hour<18 ? "Good afternoon" : "Good evening");
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
        ram.setText("RAM: "+info.availMem/1048576+" MB available");
    }

    private void refreshApps() {
        PackageManager pm=getPackageManager();
        Map<String,ResolveInfo> list=new LinkedHashMap<>();
        Set<String> launchers=new HashSet<>();
        for(ResolveInfo home:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0))
            launchers.add(home.activityInfo.packageName);
        Intent intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for(ResolveInfo info:pm.queryIntentActivities(intent,0)) {
            String pkg=info.activityInfo.packageName;
            if(!pkg.equals(getPackageName()) && !launchers.contains(pkg)) list.put(pkg,info);
        }
        apps.clear(); apps.addAll(list.values());
        apps.sort((a,b)->{
            int aa=priority(a.activityInfo.packageName), bb=priority(b.activityInfo.packageName);
            if(aa!=bb)return Integer.compare(aa,bb);
            return a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString());
        });
        if(rememberedPackage!=null) for(int i=0;i<apps.size();i++)
            if(apps.get(i).activityInfo.packageName.equals(rememberedPackage)) page=i/4;
        page=Math.max(0,Math.min(page,Math.max(0,(apps.size()-1)/4)));
        renderPage();
    }

    private int priority(String pkg) {
        for(int i=0;i<favorites.length;i++)if(favorites[i].equals(pkg))return i;
        return favorites.length;
    }

    private void renderPage() {
        boolean hadFocus=getCurrentFocus()!=null && getCurrentFocus().getTag() instanceof String;
        grid.getViewTreeObserver().removeOnGlobalFocusChangeListener(focusListener);
        if(lens!=null){lens.removeCallbacks(lens);grid.removeView(lens);}
        for(View card:cards)grid.removeView((View)card.getParent());
        cards.clear();
        int margin=compact ? px(26):Math.round(width*.055f);
        int gap=px(16);
        int slot=(width-margin*2)/columns;
        int tileWidth=Math.min(px(240),slot-gap);
        int tileHeight=Math.round(tileWidth*9f/16f);
        int y=compact ? height-2*(tileHeight+gap)-px(79): Math.round(height*.668f);
        int rows=compact ? 2:1;
        FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(width-2*margin+px(12),rows*tileHeight+(rows-1)*gap+px(46));
        tp.leftMargin=margin-px(6);tp.topMargin=y-px(23);
        tray.setLayoutParams(tp);tray.setVisibility(apps.isEmpty()?View.GONE:View.VISIBLE);
        for(int i=page*4;i<Math.min(apps.size(),page*4+4);i++){
            ResolveInfo app=apps.get(i);
            int n=i-page*4;
            FrameLayout holder=new FrameLayout(this); holder.setClipChildren(false);
            place(grid,holder,margin+n%columns*slot,y+n/columns*(tileHeight+gap),slot,tileHeight);
            FrameLayout card=createCard(app,tileWidth,tileHeight);
            place(holder,card,(slot-tileWidth)/2,0,tileWidth,tileHeight);
            cards.add(card);
        }
        lens=new FocusLens(this);grid.addView(lens,new FrameLayout.LayoutParams(-1,-1));
        grid.getViewTreeObserver().addOnGlobalFocusChangeListener(focusListener);
        if(!cards.isEmpty()){
            View target=cards.get(0);
            for(View card:cards)if(card.getTag().equals(rememberedPackage))target=card;
            if(hadFocus||getCurrentFocus()==null||getCurrentFocus()==root)target.requestFocus();
            else if(getCurrentFocus().getTag()==null && rememberedPackage==null)target.requestFocus();
        } else clear.requestFocus();
        grid.post(()->lens.followFocus());
    }

    private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener=(old,next)->{
        if(lens!=null)lens.followFocus();
    };

    private FrameLayout createCard(ResolveInfo app,int w,int h) {
        PackageManager pm=getPackageManager();
        String label=app.loadLabel(pm).toString();
        String pkg=app.activityInfo.packageName;
        FrameLayout card=new FrameLayout(this);
        card.setId(R.id.card);card.setTag(pkg);card.setContentDescription(label);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff352940,0xff110f20});
        if(pkg.equals(favorites[0]))bg.setColors(new int[]{0xff5c1a24,0xff300512,0xff400111});
        bg.setCornerRadius(px(24));card.setBackground(bg);card.setClipToOutline(true);
        Drawable art=app.activityInfo.loadBanner(pm);
        if(art==null)art=app.activityInfo.applicationInfo.loadBanner(pm);
        ImageView image=new ImageView(this);
        if(art!=null){
            image.setScaleType(ImageView.ScaleType.FIT_XY);image.setImageDrawable(art);
            if(pkg.equals(favorites[0])){
                image.setColorFilter(new ColorMatrixColorFilter(new float[]{0,0,0,0,255,0,0,0,0,12,0,0,0,0,28,1.2f,-1.2f,0,0,0}));
                image.setScaleX(.88f);image.setScaleY(.88f);
            }
            card.addView(image,new FrameLayout.LayoutParams(-1,-1));
        }else{
            image.setImageDrawable(app.loadIcon(pm));image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            place(card,image,(w-px(65))/2,px(12),px(65),px(65));
            TextView name=text(label,18);name.setGravity(Gravity.CENTER);
            place(card,name,0,h-px(34),w,px(28));
        }
        card.setFocusable(true);card.setClickable(true);
        card.setOnClickListener(v->launch(app));
        card.setOnLongClickListener(v->{open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));return true;});
        return card;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(event.getAction()!=KeyEvent.ACTION_DOWN)return super.dispatchKeyEvent(event);
        View focused=getCurrentFocus();
        int index=cards.indexOf(focused);
        int key=event.getKeyCode();
        if(index>=0){
            int target=index;
            if(key==KeyEvent.KEYCODE_DPAD_LEFT)target=index-1;
            else if(key==KeyEvent.KEYCODE_DPAD_RIGHT)target=index+1;
            else if(key==KeyEvent.KEYCODE_DPAD_UP){
                if(compact&&index>=columns) target=index-columns;
                else{rememberedPackage=(String)focused.getTag();clear.requestFocus();return true;}
            }else if(key==KeyEvent.KEYCODE_DPAD_DOWN){
                if(compact&&index+columns<cards.size())target=index+columns;
                else{showLibrary();return true;}
            }else return super.dispatchKeyEvent(event);
            if(target>=0&&target<cards.size())cards.get(target).requestFocus();
            else if(target<0&&page>0){
                page--;rememberedPackage=apps.get(page*4+3).activityInfo.packageName;renderPage();
            }else if(target>=cards.size()&&(page+1)*4<apps.size()){
                page++;rememberedPackage=apps.get(page*4).activityInfo.packageName;renderPage();
            }
            return true;
        }
        if(focused==clear&&key==KeyEvent.KEYCODE_DPAD_DOWN&&!cards.isEmpty()){
            for(View card:cards)if(card.getTag().equals(rememberedPackage)){card.requestFocus();return true;}
            cards.get(0).requestFocus();return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void showLibrary() {
        if(apps.isEmpty()){Toast.makeText(this,"No TV apps found",Toast.LENGTH_SHORT).show();return;}
        String[] names=new String[apps.size()];
        for(int i=0;i<names.length;i++)names[i]=apps.get(i).loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle("All apps").setItems(names,(d,i)->launch(apps.get(i))).setNegativeButton("Close",null).show();
    }

    private void launch(ResolveInfo app) {
        rememberedPackage=app.activityInfo.packageName;
        open(new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(app.activityInfo.packageName,app.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void open(Intent intent) {
        try {startActivity(intent);}catch(ActivityNotFoundException|SecurityException e){
            Toast.makeText(this,"Unavailable on this TV",Toast.LENGTH_SHORT).show();
        }
    }

    private void showInputs() {
        ArrayList<TvInputInfo> list=new ArrayList<>();
        TvInputManager manager=(TvInputManager)getSystemService(TV_INPUT_SERVICE);
        if(manager!=null)for(TvInputInfo info:manager.getTvInputList()){
            if(info.isPassthroughInput()&&!info.isHidden(this))list.add(info);
        }
        String[] labels=new String[list.size()+1];
        for(int i=0;i<list.size();i++){
            TvInputInfo info=list.get(i);
            CharSequence alias=info.loadCustomLabel(this);
            labels[i]=String.valueOf(alias==null||alias.length()==0?info.loadLabel(this):alias);
        }
        labels[list.size()]="Live TV";
        new AlertDialog.Builder(this).setTitle("Inputs").setItems(labels,(d,i)->{
            if(i==list.size())open(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("content://android.media.tv/channel")));
            else open(new Intent(Intent.ACTION_VIEW).setDataAndType(TvContract.buildChannelUriForPassthroughInput(list.get(i).getId()),"vnd.android.cursor.item/channel"));
        }).setNegativeButton("Close",null).show();
    }

    private void clearApps() {
        ActivityManager manager=(ActivityManager)getSystemService(ACTIVITY_SERVICE);
        for(ResolveInfo app:apps) if(priority(app.activityInfo.packageName)<favorites.length)
            manager.killBackgroundProcesses(app.activityInfo.packageName);
        refreshStatus();
        Toast.makeText(this,Build.VERSION.SDK_INT>=34?"Android limits background cleanup to the app itself":"Background cleanup requested",Toast.LENGTH_SHORT).show();
    }



    /** One optical surface shared by the entire dock. Only draws during a focus transition. */
    static final class FocusLens extends View implements Runnable {
        final MainActivity theme;
        final ViewGroup grid;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF bounds = new RectF();
        final Matrix transform = new Matrix();
        final Shader glint;
        final Shader sweep;
        final Shader bevel;
        final Shader film;
        final Shader refraction;
        final BitmapShader glass;
        final Shader shadow;
        final float unit;
        View selected;
        View departing;
        long startTime;
        float centerX;
        float originX;
        float originY;
        float centerY;
        float startLift;
        float exitLift;
        float travel;
        float light;
        int direction = 1;
        boolean moving;

        FocusLens(MainActivity theme) {
            super(theme);
            this.theme = theme;
            grid = theme.grid;
            unit = theme.scale;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setFocusable(false);
            setClickable(false);
            Shader.TileMode clamp = Shader.TileMode.CLAMP;
            glass = theme.backdrop == null ? null : new BitmapShader(theme.backdrop, clamp, clamp);
            // The lens is painted in a 284 by 168 local coordinate space.
            bevel = new SweepGradient(0, 0,
                new int[]{0x75c2ccff,0xf8ffffff,0x656785bf,0xe6f6fcff,0x43586297,
                          0x98c0b5db,0xffffffff,0x75eeeaff,0xebffffff,0x75c2ccff},
                new float[]{0,.075f,.19f,.33f,.43f,.50f,.58f,.72f,.92f,1});
            film = new LinearGradient(-24,-84,4,84,
                new int[]{0xafffffff,0x46ffffff,0x1dfbfbff,0x07ffffff,0x1606082a,0x56dadfff},
                new float[]{0,.16f,.29f,.48f,.82f,1}, clamp);
            refraction = new LinearGradient(0,-84,0,84,
                new int[]{0xc6faffff,0x628cb4ff,0x2cbdcbff,0x8653427d,0x67ccddff,0xd1ffffff},
                new float[]{0,.095f,.27f,.72f,.93f,1}, clamp);
            glint = new RadialGradient(0,0,1,new int[]{0xffffffff,0x97fffaff,0x00ffffff},
                new float[]{0,.24f,1},clamp);
            sweep = new LinearGradient(-56,-14,56,14,
                new int[]{0x00ffffff,0x19ffffff,0x74ffffff,0x24ffffff,0x00ffffff},
                new float[]{0,.32f,.49f,.68f,1},clamp);
            shadow = new RadialGradient(0,0,1,0xa6020318,0x0001000c,clamp);
        }

        private float xOf(View card) {
            View holder = (View) card.getParent();
            return holder.getX() + card.getLeft() + card.getWidth() * .5f;
        }

        private float yOf(View card) {
            View holder = (View) card.getParent();
            return holder.getY() + card.getTop() + card.getHeight() * .5f;
        }

        private void lift(View tile, float amount) {
            if (tile == null) return;
            tile.setScaleX(1 + .10f * amount);
            tile.setScaleY(1 + .10f * amount);
            tile.setTranslationY(-unit * 19 * amount);
            tile.setTranslationZ(unit * 12 * amount);
            tile.setAlpha(1 - .16f * amount);
        }

        void followFocus() {
            View next = grid.findFocus();
            if (next != null && (next.getId() != R.id.card || next.getParent() == null)) next = null;
            if (next == selected) {
                if (selected != null) invalidate();
                return;
            }
            if (next != null && next.getWidth() == 0) return;
            removeCallbacks(this);
            if (departing != next) lift(departing, 0);
            departing = selected;
            exitLift = departing == null ? 0 : -departing.getTranslationY() / (19 * unit);
            selected = next;
            if (next != null) {
                startLift = -next.getTranslationY() / (19 * unit);
                if (departing == null) {
                    centerX = xOf(next);
                    centerY = yOf(next);
                }
                originX = centerX;
                originY = centerY;
                direction = xOf(next) >= centerX ? 1 : -1;
                String app = String.valueOf(next.getContentDescription()).toLowerCase(Locale.ROOT);
                int color = app.contains("spotify") ? 0xc500ef9a :
                            app.contains("play store") ? 0xc45a9aff : 0xd5ff304c;
                theme.traySurface.glow = new RadialGradient(0,0,theme.px(190),color,
                    color & 0xffffff,Shader.TileMode.CLAMP);
            }
            moving = true;
            startTime = android.os.SystemClock.uptimeMillis();
            run();
        }

        @Override public void run() {
            if (selected != null && selected.getParent() == null) {
                followFocus();
                return;
            }
            // Use a short display-frame clock, local to Home, even on TVs
            // where system property animations finish in a single frame.
            long elapsed = android.os.SystemClock.uptimeMillis() - startTime;
            float settle = Math.min(1, elapsed / 190f);
            lift(departing, exitLift * (1 - settle) * (1 - settle));
            if (settle >= 1) departing = null;
            if (selected != null) {
                float t = Math.min(1, elapsed / 305f);
                float spring = 1 + (t - 1) * (t - 1) * (2.12f * (t - 1) + 1.12f);
                float slide = Math.min(1, elapsed / 245f);
                float position = 1 - (1 - slide) * (1 - slide) * (1 - slide);
                lift(selected, startLift + (1 - startLift) * spring);
                centerX = originX + (xOf(selected) - originX) * position;
                centerY = originY + (yOf(selected) - 19 * unit - originY) * spring;
                travel = (float) Math.sin(Math.PI * slide);
                light = Math.min(1, elapsed / 490f);
                theme.traySurface.glowX = centerX - theme.tray.getX();
                theme.tray.invalidate();
            }
            moving = selected == null ? settle < 1 : light < 1;
            invalidate();
            if (moving) postOnAnimation(this);
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(this);
            super.onDetachedFromWindow();
        }

        private void coat(Canvas canvas, Shader shader, float inset, float thickness) {
            bounds.set(-142 + inset, -84 + inset, 142 - inset, 84 - inset);
            paint.setShader(shader);
            paint.setStyle(thickness == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(thickness);
            canvas.drawRoundRect(bounds, 36 - inset, 36 - inset, paint);
        }

        private void reflection(Canvas canvas, float x, float y, float width, float height) {
            transform.setScale(width, height);
            transform.postTranslate(x, y);
            glint.setLocalMatrix(transform);
            coat(canvas, glint, 0, 0);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (selected == null || selected.getParent() == null) return;
            if (!moving) {
                centerX = xOf(selected);
                centerY = yOf(selected) + selected.getTranslationY();
            }
            canvas.save();
            canvas.translate(centerX, centerY);
            canvas.scale((selected.getWidth() * 1.10f + 20 * unit) / 284f * (1 + .075f * travel),
                (selected.getHeight() * 1.10f + 20 * unit) / 168f * (1 - .055f * travel));
            paint.setStyle(Paint.Style.FILL);
            transform.setScale(143,16);
            transform.postTranslate(0,89);
            shadow.setLocalMatrix(transform);
            paint.setShader(shadow);
            canvas.drawOval(-143,84,143,106,paint);

            // Sample the wallpaper through a curved, thick perimeter and
            // leave the central brand mark legible through the clear face.
            if (glass != null) {
                transform.setScale(-theme.width * .62f / theme.backdrop.getWidth(),
                                   -theme.height * .50f / theme.backdrop.getHeight());
                transform.postTranslate(centerX * .62f, (centerY + grid.getTop() + theme.height * .29f) * .5f);
                glass.setLocalMatrix(transform);
                paint.setAlpha(195);
                coat(canvas, glass, 5, 10);
                paint.setAlpha(255);
            }
            coat(canvas, refraction, 5, 10);
            coat(canvas, film, 0, 0);
            paint.setColor(0x900f1026);
            coat(canvas, null, 10, 2);
            paint.setColor(0xffffffff);
            coat(canvas, bevel, 1.5f, 3);
            paint.setAlpha(181);
            coat(canvas, bevel, 9, 1.3f);
            paint.setAlpha(255);
            reflection(canvas, -92 + 24 * light, -80, 64, 9);
            reflection(canvas, 94 - 12 * light, 80, 53, 7);
            reflection(canvas, -139, -31, 6, 31);
            reflection(canvas, 139, 25, 5, 29);
            if (light < 1) {
                transform.setTranslate(direction * (light * 480 - 240),0);
                sweep.setLocalMatrix(transform);
                coat(canvas, sweep, 1, 0);
            }
            canvas.restore();
        }
    }

    static final class Surface extends Drawable {
        final MainActivity theme;
        final View owner;
        final boolean dividers;
        final boolean dock;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF rect = new RectF();
        final Matrix lens = new Matrix();
        final int[] location = new int[2];
        final BitmapShader frost;
        Shader shine;
        Shader edge;
        Shader glow;
        float glowX;
        float radius;

        Surface(MainActivity theme, View view, boolean dividers, boolean dock) {
            this.theme = theme;
            owner = view;
            this.dividers = dividers;
            this.dock = dock;
            glowX = theme.px(147);
            if (dock) glow = new RadialGradient(0, 0, theme.px(200), 0xb8fc2742, 0x00e32444, Shader.TileMode.CLAMP);
            frost = theme.backdrop == null ? null : new BitmapShader(theme.backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }

        @Override protected void onBoundsChange(Rect bounds) {
            if (bounds.isEmpty()) return;
            rect.set(bounds);
            rect.inset(1, 1);
            radius = dock ? theme.px(46) : rect.height() / 2;
            shine = new LinearGradient(0, 0, 0, rect.height(),
                new int[]{0x42fffaff, 0x25e6e6ff, 0x146b6585, 0x25f0ebff},
                new float[]{0, .22f, .72f, 1}, Shader.TileMode.CLAMP);
            edge = new LinearGradient(0, 0, rect.width() * .35f, rect.height(),
                new int[]{0xaffffaff, 0x53fff0ff, 0x29f1f5ff, 0x67fff4ff},
                null, Shader.TileMode.MIRROR);
        }

        @Override public void draw(Canvas canvas) {
            if (rect.isEmpty()) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff171425);
            canvas.drawRoundRect(rect, radius, radius, paint);
            if (frost != null) {
                owner.getLocationInWindow(location);
                lens.setScale(theme.width * 1.045f / theme.backdrop.getWidth(),
                              theme.height * 1.045f / theme.backdrop.getHeight());
                lens.postTranslate(-location[0] * 1.045f - rect.centerX() * .045f,
                                   -location[1] * 1.045f - rect.centerY() * .045f);
                frost.setLocalMatrix(lens);
                paint.setShader(frost);
                paint.setAlpha(202);
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
            paint.setAlpha(255);
            paint.setShader(shine);
            canvas.drawRoundRect(rect, radius, radius, paint);
            if (dock) {
                lens.setTranslate(glowX, rect.bottom);
                glow.setLocalMatrix(lens);
                paint.setShader(glow);
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
            paint.setShader(edge);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(theme.px(dock ? 1.7f : 1.25f));
            canvas.drawRoundRect(rect, radius, radius, paint);
            paint.setShader(null);
            if (dividers) {
                ViewGroup row = (ViewGroup) owner;
                paint.setColor(0x70ffffff);
                paint.setStrokeWidth(1);
                for (int i = 1; i < row.getChildCount(); i++) {
                    int x = row.getChildAt(i).getLeft();
                    canvas.drawLine(x, rect.height() * .27f, x, rect.height() * .73f, paint);
                }
            }
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
