package com.mohamedgomaa.mahfaza;
import android.app.*;import android.content.*;import android.database.Cursor;import android.graphics.*;import android.hardware.biometrics.*;import android.net.Uri;import android.os.*;import android.provider.*;import android.security.keystore.*;import android.text.*;import android.view.*;import android.widget.*;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.security.*;import java.text.*;import java.util.*;import java.util.concurrent.*;
import javax.crypto.*;import javax.crypto.spec.*;
import org.json.*;
public class MainActivity extends Activity{
 static final int REQ_IMPORT=1,REQ_BACKUP=2,REQ_RESTORE_BK=3;
 SharedPreferences sp; String expr="",pin=""; boolean vaultOpen=false; TextView display,sub; File vaultDir; JSONArray items=new JSONArray(); String album="الكل"; ExecutorService ex=Executors.newSingleThreadExecutor();
 int GREEN=0xFF0B3D2E,GOLD=0xFFC9A227,CREAM=0xFFF7F1E3,DARK=0xFF17211C;
 protected void onCreate(Bundle b){super.onCreate(b);sp=getSharedPreferences("m",0);vaultDir=new File(getFilesDir(),"vault");vaultDir.mkdirs();loadMeta();showCalc();
  new Thread(()->checkUpdate(false)).start();}
 protected void onPause(){super.onPause();if(vaultOpen&&sp.getBoolean("autolock",true)){vaultOpen=false;pin="";showCalc();}}
 int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
 TextView tv(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setPadding(dp(8),dp(6),dp(8),dp(6));return t;}
 Button btn(String s,int bg,int fg){Button b=new Button(this);b.setText(s);b.setTextColor(fg);b.setTextSize(16);b.setAllCaps(false);android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(bg);d.setCornerRadius(dp(14));b.setBackground(d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.setMargins(dp(4),dp(4),dp(4),dp(4));b.setLayoutParams(p);return b;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(dp(14),dp(14),dp(14),dp(14));l.setBackgroundColor(CREAM);return l;}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 // ---------- Calculator ----------
 void showCalc(){getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);LinearLayout root=col();root.setBackgroundColor(0xFF101613);
  TextView title=tv("آلة حاسبة",20,0xFFB9C4BC,false);root.addView(title);
  display=tv("0",44,Color.WHITE,true);display.setGravity(Gravity.END);display.setMinHeight(dp(90));root.addView(display);
  sub=tv("",14,0xFF8FA398,false);sub.setGravity(Gravity.END);root.addView(sub);
  String[][] rows={{"C","⌫","%","÷"},{"7","8","9","×"},{"4","5","6","−"},{"1","2","3","+"},{"±","0",".","="}};
  for(String[] row:rows){LinearLayout r=new LinearLayout(this);for(String k:row){Button b=btn(k,k.equals("=")?GOLD:(k.matches("[0-9.]")?0xFF232B26:0xFF2E3A32),k.equals("=")?DARK:Color.WHITE);b.setTextSize(22);b.setLayoutParams(new LinearLayout.LayoutParams(0,dp(72),1));((LinearLayout.LayoutParams)b.getLayoutParams()).setMargins(dp(4),dp(4),dp(4),dp(4));b.setOnClickListener(v->key(k));r.addView(b);}root.addView(r);}
  TextView foot=tv(sp.contains("pinhash")?"":"أول مرة: اكتب رقماً سرياً من 4 إلى 8 أرقام ثم اضغط = مرتين",12,0xFF77857B,false);foot.setGravity(Gravity.CENTER);root.addView(foot);
  setContentView(root);}
 String pendingPin=null;
 void key(String k){
  if(k.equals("C")){expr="";}
  else if(k.equals("⌫")){if(!expr.isEmpty())expr=expr.substring(0,expr.length()-1);}
  else if(k.equals("±")){if(expr.startsWith("-"))expr=expr.substring(1);else expr="-"+expr;}
  else if(k.equals("=")){
   if(!sp.contains("pinhash")){
    if(expr.matches("\\d{4,8}")){if(pendingPin==null){pendingPin=expr;expr="";sub.setText("أعد كتابة الرقم السري ثم =");display.setText("0");return;}
     if(pendingPin.equals(expr)){setPin(expr);pin=expr;vaultOpen=true;pendingPin=null;expr="";showVault();return;}
     pendingPin=null;expr="";toast("الرقمان غير متطابقين"); }
   } else if(expr.matches("\\d{4,8}")&&checkPin(expr)){
     if(System.currentTimeMillis()<sp.getLong("lockuntil",0)){toast("محاولات كثيرة، انتظر قليلاً");expr="";display.setText("0");return;}
     pin=expr;vaultOpen=true;expr="";sp.edit().putInt("fails",0).apply();showVault();return;
   } else {
     // wrong PIN attempt if pure digits 4-8 and not a calc result context
     if(expr.matches("\\d{4,8}"))registerFail();
     try{double r=eval(expr.replace("×","*").replace("÷","/").replace("−","-"));sub.setText(expr+" =");expr=fmt(r);}catch(Exception e){expr="";sub.setText("خطأ");}
   }
  } else expr+=k;
  display.setText(expr.isEmpty()?"0":expr);}
 String fmt(double r){if(r==Math.rint(r)&&Math.abs(r)<1e15)return String.valueOf((long)r);return new DecimalFormat("0.########").format(r);}
 double eval(String s){return new Object(){int pos;double parse(){double v=term();while(pos<s.length()&&(s.charAt(pos)=='+'||s.charAt(pos)=='-')){char o=s.charAt(pos++);double t=term();v=o=='+'?v+t:v-t;}return v;}
  double term(){double v=factor();while(pos<s.length()&&(s.charAt(pos)=='*'||s.charAt(pos)=='/'||s.charAt(pos)=='%')){char o=s.charAt(pos++);double t=factor();v=o=='*'?v*t:o=='/'?v/t:v%t;}return v;}
  double factor(){int st=pos;if(pos<s.length()&&(s.charAt(pos)=='-'||s.charAt(pos)=='+'))pos++;while(pos<s.length()&&(Character.isDigit(s.charAt(pos))||s.charAt(pos)=='.'))pos++;return Double.parseDouble(s.substring(st,pos));}}.parse();}
 String hash(String p){try{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] h=d.digest(("mahfaza:"+p).getBytes(StandardCharsets.UTF_8));StringBuilder sb=new StringBuilder();for(byte x:h)sb.append(String.format("%02x",x));return sb.toString();}catch(Exception e){return "";}}
 void setPin(String p){sp.edit().putString("pinhash",hash(p)).apply();}
 boolean checkPin(String p){return hash(p).equals(sp.getString("pinhash",""));}
 void registerFail(){int f=sp.getInt("fails",0)+1;SharedPreferences.Editor e=sp.edit().putInt("fails",f);String log=sp.getString("faillog","");log=new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date())+" محاولة خاطئة\n"+log;if(log.length()>2000)log=log.substring(0,2000);e.putString("faillog",log);
  if(f>=5){e.putLong("lockuntil",System.currentTimeMillis()+60000);e.putInt("fails",0);
   NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);nm.createNotificationChannel(new NotificationChannel("a","تنبيهات",NotificationManager.IMPORTANCE_HIGH));
   nm.notify(7,new Notification.Builder(this,"a").setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("تنبيه أمان").setContentText("5 محاولات خاطئة لفتح المحفظة الخاصة").build());}
  e.apply();}
 // ---------- Crypto ----------
 SecretKey keyFor(String p)throws Exception{SecretKeyFactory f=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");byte[] salt=Base64.getDecoder().decode(sp.getString("salt",makeSalt()));return new SecretKeySpec(f.generateSecret(new PBEKeySpec(p.toCharArray(),salt,60000,256)).getEncoded(),"AES");}
 String makeSalt(){byte[] s=new byte[16];new SecureRandom().nextBytes(s);String v=Base64.getEncoder().encodeToString(s);sp.edit().putString("salt",v).apply();return v;}
 byte[] crypt(byte[] in,boolean enc,String p)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");if(enc){byte[] iv=new byte[12];new SecureRandom().nextBytes(iv);c.init(Cipher.ENCRYPT_MODE,keyFor(p),new GCMParameterSpec(128,iv));byte[] out=c.doFinal(in);byte[] r=new byte[12+out.length];System.arraycopy(iv,0,r,0,12);System.arraycopy(out,0,r,12,out.length);return r;}
  c.init(Cipher.DECRYPT_MODE,keyFor(p),new GCMParameterSpec(128,Arrays.copyOf(in,12)));return c.doFinal(in,12,in.length-12);}
 void loadMeta(){try{File f=new File(vaultDir,"meta.json");if(f.exists())items=new JSONArray(new String(readAll(f),StandardCharsets.UTF_8));}catch(Exception e){items=new JSONArray();}}
 void saveMeta(){try{writeAll(new File(vaultDir,"meta.json"),items.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception e){}}
 byte[] readAll(File f)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream i=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=i.read(b))>0)o.write(b,0,n);}return o.toByteArray();}
 void writeAll(File f,byte[] d)throws Exception{try(OutputStream o=new FileOutputStream(f)){o.write(d);}}
 // ---------- Vault ----------
 void showVault(){getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);ScrollView sv=new ScrollView(this);LinearLayout root=col();sv.addView(root);
  root.addView(tv("🔐 محفظة خاصة",26,GREEN,true));
  long total=0;for(int i=0;i<items.length();i++)total+=items.optJSONObject(i).optLong("size");
  root.addView(tv(items.length()+" عنصر • "+(total/1048576.0>1?String.format("%.1f ميجا",total/1048576.0):(total/1024)+" كيلوبايت")+" • مشفرة داخل التطبيق",14,0xFF5A6B5E,false));
  Button imp=btn("➕ إخفاء صور وفيديوهات من المعرض",GREEN,Color.WHITE);imp.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","video/*"});i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,REQ_IMPORT);});root.addView(imp);
  // albums
  Set<String> albums=new TreeSet<>();albums.add("الكل");for(int i=0;i<items.length();i++)albums.add(items.optJSONObject(i).optString("album","عام"));
  HorizontalScrollView hs=new HorizontalScrollView(this);LinearLayout ar=new LinearLayout(this);
  for(String a:albums){Button b=btn(a,a.equals(album)?GOLD:Color.WHITE,DARK);b.setLayoutParams(new LinearLayout.LayoutParams(-2,dp(44)));b.setOnClickListener(v->{album=a;showVault();});ar.addView(b);}
  Button na=btn("＋ ألبوم",Color.WHITE,GREEN);na.setLayoutParams(new LinearLayout.LayoutParams(-2,dp(44)));na.setOnClickListener(v->inputDialog("ألبوم جديد","اسم الألبوم",s->{album=s;showVault();}));ar.addView(na);
  hs.addView(ar);root.addView(hs);
  GridLayout grid=new GridLayout(this);grid.setColumnCount(3);root.addView(grid);
  for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);if(!album.equals("الكل")&&!album.equals(o.optString("album","عام")))continue;
   LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.setPadding(dp(4),dp(4),dp(4),dp(4));
   ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(105),dp(105)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFFDCE5DC);
   boolean video=o.optString("type").startsWith("video");
   if(video)iv.setImageResource(android.R.drawable.ic_media_play);
   else ex.execute(()->{try{byte[] raw=crypt(readAll(new File(vaultDir,o.optString("file"))),false,pin);Bitmap bm=BitmapFactory.decodeByteArray(raw,0,raw.length);if(bm!=null){Bitmap th=Bitmap.createScaledBitmap(bm,240,240,true);runOnUiThread(()->iv.setImageBitmap(th));}}catch(Exception e){}});
   cell.addView(iv);TextView nm=tv((video?"🎬 ":"🖼 ")+o.optString("name"),11,DARK,false);nm.setMaxLines(1);nm.setEllipsize(TextUtils.TruncateAt.END);cell.addView(nm);
   final int idx=i;cell.setOnClickListener(v->itemMenu(idx));grid.addView(cell);}
  if(items.length()==0)root.addView(tv("الخزنة فارغة. اضغط «إخفاء صور وفيديوهات» واختر من المعرض، وستُنقل وتُشفّر هنا وتختفي من المعرض.",15,0xFF5A6B5E,false));
  Button set=btn("⚙ الإعدادات والأمان والنسخة الاحتياطية",Color.WHITE,GREEN);set.setOnClickListener(v->settings());root.addView(set);
  Button lock=btn("🔒 قفل الآن",0xFF8B2E2E,Color.WHITE);lock.setOnClickListener(v->{vaultOpen=false;pin="";showCalc();});root.addView(lock);
  root.addView(tv("صنع بواسطة محمد جمعة",12,0xFF8A978D,false));
  setContentView(sv);}
 interface Cb{void ok(String s);}
 void inputDialog(String title,String hint,Cb cb){EditText e=new EditText(this);e.setHint(hint);new AlertDialog.Builder(this).setTitle(title).setView(e).setPositiveButton("تم",(d,w)->{String s=e.getText().toString().trim();if(!s.isEmpty())cb.ok(s);}).setNegativeButton("إلغاء",null).show();}
 void itemMenu(int idx){JSONObject o=items.optJSONObject(idx);String[] opts={"فتح","استعادة للمعرض","نقل لألبوم","حذف نهائي"};
  new AlertDialog.Builder(this).setTitle(o.optString("name")).setItems(opts,(d,w)->{
   if(w==0)openItem(o);else if(w==1)restore(o);else if(w==2)inputDialog("نقل لألبوم","اسم الألبوم",s->{try{o.put("album",s);saveMeta();showVault();}catch(Exception e){}});
   else new AlertDialog.Builder(this).setTitle("حذف نهائي؟").setMessage("لن يمكن استرجاعه.").setPositiveButton("احذف",(x,y)->{new File(vaultDir,o.optString("file")).delete();items.remove(idx);saveMeta();showVault();}).setNegativeButton("إلغاء",null).show();
  }).show();}
 void openItem(JSONObject o){ex.execute(()->{try{byte[] raw=crypt(readAll(new File(vaultDir,o.optString("file"))),false,pin);
   if(o.optString("type").startsWith("video")){File tmp=new File(getCacheDir(),"play.mp4");writeAll(tmp,raw);runOnUiThread(()->{LinearLayout root=col();root.setBackgroundColor(Color.BLACK);VideoView vv=new VideoView(this);vv.setVideoPath(tmp.getAbsolutePath());vv.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));MediaController mc=new MediaController(this);mc.setAnchorView(vv);vv.setMediaController(mc);root.addView(vv);Button back=btn("رجوع",GOLD,DARK);back.setOnClickListener(v->{tmp.delete();showVault();});root.addView(back);setContentView(root);vv.start();});}
   else{Bitmap bm=BitmapFactory.decodeByteArray(raw,0,raw.length);runOnUiThread(()->{LinearLayout root=col();root.setBackgroundColor(Color.BLACK);ImageView iv=new ImageView(this);iv.setImageBitmap(bm);iv.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));iv.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(iv);Button back=btn("رجوع",GOLD,DARK);back.setOnClickListener(v->showVault());root.addView(back);setContentView(root);});}
  }catch(Exception e){runOnUiThread(()->toast("تعذر الفتح: "+e.getMessage()));}});}
 void restore(JSONObject o){ex.execute(()->{try{byte[] raw=crypt(readAll(new File(vaultDir,o.optString("file"))),false,pin);
   ContentValues cv=new ContentValues();cv.put(MediaStore.MediaColumns.DISPLAY_NAME,o.optString("name"));cv.put(MediaStore.MediaColumns.MIME_TYPE,o.optString("type"));
   boolean video=o.optString("type").startsWith("video");cv.put(MediaStore.MediaColumns.RELATIVE_PATH,video?Environment.DIRECTORY_MOVIES+"/محفظة خاصة":Environment.DIRECTORY_PICTURES+"/محفظة خاصة");
   Uri uri=getContentResolver().insert(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);
   try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(raw);}
   runOnUiThread(()->toast("رجع للمعرض ✅"));
  }catch(Exception e){runOnUiThread(()->toast("تعذرت الاستعادة"));}});}
 void settings(){ScrollView sv=new ScrollView(this);LinearLayout root=col();sv.addView(root);root.addView(tv("⚙ الإعدادات والأمان",24,GREEN,true));
  Button bio=btn(sp.getBoolean("bio",false)?"بصمة الإصبع: مفعّلة":"تفعيل بصمة الإصبع",Color.WHITE,GREEN);bio.setOnClickListener(v->fingerprint());root.addView(bio);
  Button ch=btn("تغيير الرقم السري",Color.WHITE,GREEN);ch.setOnClickListener(v->inputDialog("رقم سري جديد","4 إلى 8 أرقام",s->{if(s.matches("\\d{4,8}"))changePin(s);else toast("4 إلى 8 أرقام");}));root.addView(ch);
  Button bk=btn("💾 تصدير نسخة احتياطية مشفرة",Color.WHITE,GREEN);bk.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_TITLE,"mahfaza-backup.bin");startActivityForResult(i,REQ_BACKUP);});root.addView(bk);
  Button rb=btn("استعادة نسخة احتياطية",Color.WHITE,GREEN);rb.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,REQ_RESTORE_BK);});root.addView(rb);
  Button up=btn("🔄 التحقق من التحديثات",Color.WHITE,GREEN);up.setOnClickListener(v->new Thread(()->checkUpdate(true)).start());root.addView(up);
  root.addView(tv("سجل المحاولات الخاطئة:\n"+(sp.getString("faillog","").isEmpty()?"لا شيء":sp.getString("faillog","")),13,DARK,false));
  root.addView(tv("تنبيه مهم: لو نسيت الرقم السري أو مسحت التطبيق من غير نسخة احتياطية، الملفات المشفرة لا يمكن استرجاعها. الاستيراد ينقل الملف ويحذف الأصل من المعرض قدر ما يسمح أندرويد.",13,0xFF8B2E2E,false));
  Button back=btn("رجوع للخزنة",GREEN,Color.WHITE);back.setOnClickListener(v->showVault());root.addView(back);
  root.addView(tv("محفظة خاصة 1.0 • صنع بواسطة محمد جمعة",12,0xFF8A978D,false));setContentView(sv);}
 void fingerprint(){try{BiometricPrompt bp=new BiometricPrompt.Builder(this).setTitle("بصمة الإصبع").setSubtitle("تفعيل فتح الخزنة بالبصمة").setNegativeButton("إلغاء",getMainExecutor(),(d,w)->{}).build();
  bp.authenticate(new CancellationSignal(),getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){sp.edit().putBoolean("bio",true).apply();toast("اتفعّلت البصمة ✅");settings();}
   public void onAuthenticationError(int c,CharSequence m){toast("البصمة: "+m);}});}catch(Exception e){toast("البصمة غير متاحة على هذا الهاتف");}}
 void changePin(String np){ex.execute(()->{try{for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);File f=new File(vaultDir,o.optString("file"));byte[] raw=crypt(readAll(f),false,pin);writeAll(f,crypt(raw,true,np));}
   pin=np;setPin(np);runOnUiThread(()->toast("اتغيّر الرقم السري ✅"));}catch(Exception e){runOnUiThread(()->toast("تعذر التغيير"));}});}
 // ---------- Import / backup ----------
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(res!=RESULT_OK||data==null)return;
  if(req==REQ_IMPORT){List<Uri> uris=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());
   toast("جاري الإخفاء والتشفير…");ex.execute(()->{int ok=0;for(Uri u:uris){try{importOne(u);ok++;}catch(Exception e){}}int f=ok;runOnUiThread(()->{toast("اتخفى "+f+" عنصر من المعرض ✅");showVault();});});}
  else if(req==REQ_BACKUP){Uri u=data.getData();ex.execute(()->{try{JSONObject bk=new JSONObject();bk.put("app","mahfaza");bk.put("salt",sp.getString("salt",""));bk.put("meta",items);JSONObject files=new JSONObject();
    for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);files.put(o.optString("file"),Base64.getEncoder().encodeToString(readAll(new File(vaultDir,o.optString("file")))));}
    bk.put("files",files);try(OutputStream out=getContentResolver().openOutputStream(u)){out.write(bk.toString().getBytes(StandardCharsets.UTF_8));}
    runOnUiThread(()->toast("اتصدّرت النسخة المشفرة ✅"));}catch(Exception e){runOnUiThread(()->toast("تعذر التصدير"));}});}
  else if(req==REQ_RESTORE_BK){Uri u=data.getData();ex.execute(()->{try{ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(u)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)o.write(b,0,n);}
    JSONObject bk=new JSONObject(o.toString("UTF-8"));if(!"mahfaza".equals(bk.optString("app")))throw new Exception("bad");
    sp.edit().putString("salt",bk.optString("salt")).apply();items=bk.optJSONArray("meta");JSONObject files=bk.optJSONObject("files");
    Iterator<String> it=files.keys();while(it.hasNext()){String k=it.next();writeAll(new File(vaultDir,k),Base64.getDecoder().decode(files.optString(k)));}
    saveMeta();runOnUiThread(()->{toast("اتستعادت النسخة ✅");showVault();});}catch(Exception e){runOnUiThread(()->toast("ملف نسخة غير صالح"));}});}}
 void importOne(Uri u)throws Exception{String name="file",type=getContentResolver().getType(u);if(type==null)type="application/octet-stream";
  try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0)name=c.getString(i);}}
  ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(u)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)o.write(b,0,n);}
  byte[] raw=o.toByteArray();String fn=UUID.randomUUID()+".enc";writeAll(new File(vaultDir,fn),crypt(raw,true,pin));
  JSONObject it=new JSONObject();it.put("name",name);it.put("type",type);it.put("file",fn);it.put("size",raw.length);it.put("album",album.equals("الكل")?"عام":album);it.put("date",System.currentTimeMillis());items.put(it);saveMeta();
  try{DocumentsContract.deleteDocument(getContentResolver(),u);}catch(Exception e){}}
 // ---------- Update ----------
 void checkUpdate(boolean manual){try{HttpURLConnection c=(HttpURLConnection)new URL("https://moalkabo.github.io/mahfaza/version.json").openConnection();c.setConnectTimeout(8000);
   String s=new String(readAll(c.getInputStream()),StandardCharsets.UTF_8);JSONObject j=new JSONObject(s);
   if(j.optInt("versionCode")>1){String url=j.optString("apk");runOnUiThread(()->new AlertDialog.Builder(this).setTitle("تحديث جديد "+j.optString("version")).setMessage("ينزّل ويتثبّت من داخل التطبيق.").setPositiveButton("حدّث الآن",(d,w)->downloadUpdate(url)).setNegativeButton("بعدين",null).show());}
   else if(manual)runOnUiThread(()->toast("أنت على أحدث نسخة ✅"));
  }catch(Exception e){if(manual)runOnUiThread(()->toast("تعذر التحقق من التحديث"));}}
 byte[] readAll(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[65536];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toByteArray();}
 void downloadUpdate(String url){ProgressDialog pd=new ProgressDialog(this);pd.setTitle("تحميل التحديث");pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);pd.setMax(100);pd.setCancelable(false);pd.show();
  new Thread(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();int len=c.getContentLength();File f=new File(getCacheDir(),"update.apk");
   try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(f)){byte[] b=new byte[65536];int n,done=0;while((n=in.read(b))>0){out.write(b,0,n);done+=n;int p=len>0?done*100/len:0;String msg=String.format("%.1f / %.1f ميجا",done/1048576.0,len/1048576.0);runOnUiThread(()->{pd.setProgress(p);pd.setMessage(msg);});}}
   runOnUiThread(()->{pd.dismiss();installApk(f);});}catch(Exception e){runOnUiThread(()->{pd.dismiss();toast("تعذر التحميل");});}}).start();}
 void installApk(File f){if(!getPackageManager().canRequestPackageInstalls()){toast("اسمح بالتثبيت من محفظة خاصة مرة واحدة");startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;}
  try{android.content.pm.PackageInstaller pi=getPackageManager().getPackageInstaller();
   android.content.pm.PackageInstaller.SessionParams params=new android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
   int sid=pi.createSession(params);android.content.pm.PackageInstaller.Session sess=pi.openSession(sid);
   try(OutputStream out=sess.openWrite("apk",0,f.length());InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);sess.fsync(out);}
   Intent cb=new Intent(this,InstallReceiver.class);PendingIntent pend=PendingIntent.getBroadcast(this,sid,cb,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
   sess.commit(pend.getIntentSender());sess.close();
  }catch(Exception e){toast("تعذر بدء التثبيت");}}
}
