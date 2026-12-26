package com.mohamedgomaa.mahfaza;
import android.app.*;import android.content.*;import android.database.Cursor;import android.graphics.*;import android.hardware.biometrics.*;import android.net.Uri;import android.os.*;import android.provider.*;import android.security.keystore.*;import android.text.*;import android.view.*;import android.widget.*;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.security.*;import java.text.*;import java.util.*;import java.util.concurrent.*;
import javax.crypto.*;import javax.crypto.spec.*;
import org.json.*;
public class MainActivity extends Activity{
 static final int REQ_IMPORT=1,REQ_BACKUP=2,REQ_RESTORE_BK=3,REQ_DELETE=4,REQ_PERM=10;
 SharedPreferences sp; String expr="",pin=""; boolean vaultOpen=false; TextView display,sub; File vaultDir; JSONArray items=new JSONArray(); String album="الكل"; boolean suppressLock=false; List<Uri> pendingDelete=new ArrayList<>(); Set<String> selected=new HashSet<>(); Map<String,String[]> galleryMeta=new HashMap<>(); Button hideBtn; ExecutorService ex=Executors.newSingleThreadExecutor();
 int GREEN=0xFF0B3D2E,GOLD=0xFFC9A227,CREAM=0xFFF7F1E3,DARK=0xFF17211C;
 protected void onCreate(Bundle b){super.onCreate(b);sp=getSharedPreferences("m",0);vaultDir=new File(getFilesDir(),"vault");vaultDir.mkdirs();loadMeta();showCalc();
  new Thread(()->checkUpdate(false)).start();}
 protected void onPause(){super.onPause();if(vaultOpen&&!suppressLock&&sp.getBoolean("autolock",true)){vaultOpen=false;pin="";showCalc();}}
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

 // streaming format M2: chunks [int len][iv+ct]
 void encryptStream(InputStream in,File out,String p)throws Exception{try(OutputStream o=new BufferedOutputStream(new FileOutputStream(out))){o.write(new byte[]{'M','2'});byte[] buf=new byte[1048576];int n;while((n=in.read(buf))>0){byte[] chunk=Arrays.copyOf(buf,n);byte[] enc=crypt(chunk,true,p);o.write((enc.length>>>24)&255);o.write((enc.length>>>16)&255);o.write((enc.length>>>8)&255);o.write(enc.length&255);o.write(enc);}}}
 boolean isM2(File f){try(InputStream i=new FileInputStream(f)){return i.read()=='M'&&i.read()=='2';}catch(Exception e){return false;}}
 void decryptTo(File f,File out,String p)throws Exception{
  if(!f.exists()||f.length()==0)throw new IOException("الملف المشفر غير موجود داخل الخزنة");
  if(!isM2(f)){
   // Legacy 1.0 format: [12-byte IV][AES-GCM ciphertext]. Stream it instead of loading the whole item in RAM.
   try(InputStream raw=new BufferedInputStream(new FileInputStream(f));OutputStream o=new BufferedOutputStream(new FileOutputStream(out))){
    byte[] iv=new byte[12];int got=0;while(got<12){int n=raw.read(iv,got,12-got);if(n<0)throw new IOException("الملف المشفر ناقص");got+=n;}
    Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,keyFor(p),new GCMParameterSpec(128,iv));
    byte[] b=new byte[65536];int n;while((n=raw.read(b))>0){byte[] plain=c.update(b,0,n);if(plain!=null&&plain.length>0)o.write(plain);}
    byte[] tail=c.doFinal();if(tail!=null&&tail.length>0)o.write(tail); // validates GCM tag; wrong PIN throws here
   }return;
  }
  try(InputStream i=new BufferedInputStream(new FileInputStream(f));OutputStream o=new BufferedOutputStream(new FileOutputStream(out))){
   if(i.read()!='M'||i.read()!='2')throw new IOException("صيغة الملف المشفر غير معروفة");
   int first;while((first=i.read())>=0){
    int b2=i.read(),b3=i.read(),b4=i.read();if((b2|b3|b4)<0)throw new IOException("الملف المشفر ناقص");
    int len=(first<<24)|(b2<<16)|(b3<<8)|b4;
    if(len<=28||len>2097152)throw new IOException("الملف المشفر تالف");
    byte[] enc=new byte[len];int got=0;while(got<len){int n=i.read(enc,got,len-got);if(n<0)throw new IOException("الملف المشفر ناقص");got+=n;}
    o.write(crypt(enc,false,p));
   }
  }
 }
 File decryptToTemp(File f)throws Exception{
  if(!f.exists()||f.length()==0)throw new IOException("الملف المشفر غير موجود داخل الخزنة");
  // 2.0/3.0 items use the current PIN. Some 1.0 items were encrypted after the PIN was cleared
  // by the old picker bug, so try the empty legacy key as a repair path.
  List<String> candidates=new ArrayList<>();candidates.add(pin==null?"":pin);if(pin!=null&&!pin.isEmpty())candidates.add("");
  Exception last=null;
  for(String candidate:candidates){
   File t=new File(getCacheDir(),"vault-open-"+UUID.randomUUID()+".tmp");
   try{decryptTo(f,t,candidate);
    if(t.length()<=0)throw new IOException("الملف بعد فك التشفير فارغ");
    if(candidate.isEmpty()&&pin!=null&&!pin.isEmpty()){
     // Repair legacy item in place so future opens use the real PIN.
     try{File repaired=new File(vaultDir,f.getName()+".repair");try(InputStream in=new BufferedInputStream(new FileInputStream(t))){encryptStream(in,repaired,pin);}
      if(repaired.length()>2){File old=new File(vaultDir,f.getName()+".old");f.renameTo(old);if(repaired.renameTo(f))old.delete();else{old.renameTo(f);repaired.delete();}}
     }catch(Exception ignored){}
    }
    return t;
   }catch(Exception e){last=e;t.delete();}
  }
  String msg=last==null?"":String.valueOf(last.getMessage());
  if(msg.contains("غير موجود")||msg.contains("ناقص")||msg.contains("تالف")||msg.contains("فارغ"))throw new IOException(msg);
  throw new IOException("فشل فك التشفير؛ الرقم السري الحالي لا يطابق هذا العنصر أو الملف تالف");
 }
 byte[] decryptAuto(File f,String p)throws Exception{File t=decryptToTemp(f);try{return readAll(t);}finally{t.delete();}}
 String normalizedMime(JSONObject o){
  String type=o.optString("type","").toLowerCase(Locale.US).trim();String name=o.optString("name","").toLowerCase(Locale.US);
  if(type.startsWith("image/")&&!type.contains("*"))return type;
  if(type.startsWith("video/")&&!type.contains("*"))return type;
  if(name.endsWith(".png"))return "image/png";if(name.endsWith(".webp"))return "image/webp";if(name.endsWith(".gif"))return "image/gif";
  if(name.endsWith(".heic"))return "image/heic";if(name.endsWith(".heif"))return "image/heif";
  if(name.endsWith(".mov"))return "video/quicktime";if(name.endsWith(".mkv"))return "video/x-matroska";if(name.endsWith(".3gp"))return "video/3gpp";if(name.endsWith(".webm"))return "video/webm";
  return type.startsWith("video")?"video/mp4":"image/jpeg";
 }
 String displayName(JSONObject o,String mime){
  String name=o.optString("name","").trim();if(name.isEmpty())name="mahfaza-"+System.currentTimeMillis();
  name=name.replaceAll("[\\\\/:*?\"<>|]","_");
  if(!name.contains(".")){String ext=mime.equals("image/png")?".png":mime.equals("image/webp")?".webp":mime.equals("video/quicktime")?".mov":mime.startsWith("video")?".mp4":".jpg";name+=ext;}
  return name;
 }
 Bitmap decodeSampled(File f,int maxSide){
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),bounds);
  if(bounds.outWidth<=0||bounds.outHeight<=0)return null;
  int sample=1;while(Math.max(bounds.outWidth,bounds.outHeight)/sample>maxSide)sample*=2;
  BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;opts.inPreferredConfig=Bitmap.Config.RGB_565;
  return BitmapFactory.decodeFile(f.getAbsolutePath(),opts);
 }
 void loadMeta(){try{File f=new File(vaultDir,"meta.json");if(f.exists())items=new JSONArray(new String(readAll(f),StandardCharsets.UTF_8));}catch(Exception e){items=new JSONArray();}}
 void saveMeta(){try{writeAll(new File(vaultDir,"meta.json"),items.toString().getBytes(StandardCharsets.UTF_8));}catch(Exception e){}}
 byte[] readAll(File f)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream i=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=i.read(b))>0)o.write(b,0,n);}return o.toByteArray();}
 void writeAll(File f,byte[] d)throws Exception{try(OutputStream o=new FileOutputStream(f)){o.write(d);}}
 // ---------- Vault ----------
 void showVault(){getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);ScrollView sv=new ScrollView(this);LinearLayout root=col();sv.addView(root);
  root.addView(tv("🔐 محفظة خاصة",26,GREEN,true));
  long total=0;for(int i=0;i<items.length();i++)total+=items.optJSONObject(i).optLong("size");
  root.addView(tv(items.length()+" عنصر • "+(total/1048576.0>1?String.format("%.1f ميجا",total/1048576.0):(total/1024)+" كيلوبايت")+" • مشفرة داخل التطبيق",14,0xFF5A6B5E,false));
  Button imp=btn("➕ إخفاء صور وفيديوهات من المعرض",GREEN,Color.WHITE);imp.setOnClickListener(v->requestGallery());root.addView(imp);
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
   else ex.execute(()->{File t=null;try{t=decryptToTemp(new File(vaultDir,o.optString("file")));Bitmap bm=decodeSampled(t,320);if(bm!=null)runOnUiThread(()->iv.setImageBitmap(bm));}catch(Exception e){}finally{if(t!=null)t.delete();}});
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
 void openItem(JSONObject o){
  ProgressDialog pd=new ProgressDialog(this);pd.setMessage("جاري فك التشفير والفتح…");pd.setCancelable(false);pd.show();
  ex.execute(()->{File tmp=null;try{
   tmp=decryptToTemp(new File(vaultDir,o.optString("file")));
   String mime=normalizedMime(o);boolean video=mime.startsWith("video");
   if(video){File play=new File(getCacheDir(),"vault-play-"+UUID.randomUUID()+"."+(mime.equals("video/quicktime")?"mov":"mp4"));
    if(!tmp.renameTo(play)){try(InputStream in=new FileInputStream(tmp);OutputStream out=new FileOutputStream(play)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}tmp.delete();}
    tmp=null;
    runOnUiThread(()->{pd.dismiss();LinearLayout root=col();root.setBackgroundColor(Color.BLACK);VideoView vv=new VideoView(this);vv.setVideoPath(play.getAbsolutePath());vv.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));MediaController mc=new MediaController(this);mc.setAnchorView(vv);vv.setMediaController(mc);root.addView(vv);
     vv.setOnErrorListener((mp,what,extra)->{toast("تعذر تشغيل الفيديو: صيغته غير مدعومة على هذا الهاتف، لكن الاستعادة للمعرض ما زالت ممكنة");return true;});
     Button back=btn("رجوع",GOLD,DARK);back.setOnClickListener(v->{vv.stopPlayback();play.delete();showVault();});root.addView(back);setContentView(root);vv.start();});
   }else{
    Bitmap bm=decodeSampled(tmp,2048);tmp.delete();tmp=null;
    if(bm==null)throw new IOException("صيغة الصورة غير مدعومة للعرض داخل التطبيق؛ جرّب الاستعادة للمعرض");
    runOnUiThread(()->{pd.dismiss();LinearLayout root=col();root.setBackgroundColor(Color.BLACK);ImageView iv=new ImageView(this);iv.setImageBitmap(bm);iv.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));iv.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(iv);Button back=btn("رجوع",GOLD,DARK);back.setOnClickListener(v->showVault());root.addView(back);setContentView(root);});
   }
  }catch(Exception e){if(tmp!=null)tmp.delete();String m=e.getMessage()==null?e.toString():e.getMessage();runOnUiThread(()->{pd.dismiss();new AlertDialog.Builder(this).setTitle("تعذر الفتح").setMessage(m).setPositiveButton("تمام",null).show();});}});}
 void restore(JSONObject o){
  ProgressDialog pd=new ProgressDialog(this);pd.setMessage("جاري فك التشفير والاستعادة للمعرض…");pd.setCancelable(false);pd.show();
  ex.execute(()->{File tmp=null;Uri uri=null;try{
   tmp=decryptToTemp(new File(vaultDir,o.optString("file")));
   String mime=normalizedMime(o);boolean video=mime.startsWith("video");String name=displayName(o,mime);
   ContentValues cv=new ContentValues();cv.put(MediaStore.MediaColumns.DISPLAY_NAME,name);cv.put(MediaStore.MediaColumns.MIME_TYPE,mime);
   cv.put(MediaStore.MediaColumns.RELATIVE_PATH,(video?Environment.DIRECTORY_MOVIES:Environment.DIRECTORY_PICTURES)+"/MahfazaPrivate");
   if(Build.VERSION.SDK_INT>=29)cv.put(MediaStore.MediaColumns.IS_PENDING,1);
   Uri collection=video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
   uri=getContentResolver().insert(collection,cv);
   if(uri==null)throw new IOException("المعرض رفض إنشاء الملف؛ اتأكد من مساحة الهاتف وحاول تاني");
   try(InputStream in=new BufferedInputStream(new FileInputStream(tmp));OutputStream out=getContentResolver().openOutputStream(uri,"w")){
    if(out==null)throw new IOException("المعرض رفض الكتابة في الملف");
    byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);out.flush();
   }
   if(Build.VERSION.SDK_INT>=29){ContentValues done=new ContentValues();done.put(MediaStore.MediaColumns.IS_PENDING,0);getContentResolver().update(uri,done,null,null);}
   long restoredSize=-1;String restoredName=name;
   try(Cursor c=getContentResolver().query(uri,new String[]{MediaStore.MediaColumns.SIZE,MediaStore.MediaColumns.DISPLAY_NAME},null,null,null)){
    if(c!=null&&c.moveToFirst()){restoredSize=c.getLong(0);if(c.getString(1)!=null)restoredName=c.getString(1);}
   }
   if(restoredSize<=0)throw new IOException("الملف اتكتب لكن المعرض لم يؤكد ظهوره؛ العنصر ما زال في الخزنة");
   // Only remove the vault copy after MediaStore confirms the restored item exists.
   File encrypted=new File(vaultDir,o.optString("file"));String fileName=o.optString("file");
   for(int i=items.length()-1;i>=0;i--)if(fileName.equals(items.optJSONObject(i).optString("file")))items.remove(i);
   saveMeta();encrypted.delete();tmp.delete();tmp=null;
   String folder=video?"Movies/MahfazaPrivate":"Pictures/MahfazaPrivate";String finalName=restoredName;
   runOnUiThread(()->{pd.dismiss();new AlertDialog.Builder(this).setTitle("رجع للمعرض ✅").setMessage(finalName+"\nالمكان: "+folder+"\nاتشال من الخزنة بعد التأكد من ظهوره في المعرض.").setPositiveButton("تمام",(d,w)->showVault()).show();});
  }catch(Exception e){
   if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}
   if(tmp!=null)tmp.delete();String m=e.getMessage()==null?e.toString():e.getMessage();
   runOnUiThread(()->{pd.dismiss();new AlertDialog.Builder(this).setTitle("تعذرت الاستعادة").setMessage(m+"\nالعنصر ما زال محفوظاً في الخزنة.").setPositiveButton("تمام",null).show();});
  }});}
 void settings(){ScrollView sv=new ScrollView(this);LinearLayout root=col();sv.addView(root);root.addView(tv("⚙ الإعدادات والأمان",24,GREEN,true));
  Button bio=btn(sp.getBoolean("bio",false)?"بصمة الإصبع: مفعّلة":"تفعيل بصمة الإصبع",Color.WHITE,GREEN);bio.setOnClickListener(v->fingerprint());root.addView(bio);
  Button ch=btn("تغيير الرقم السري",Color.WHITE,GREEN);ch.setOnClickListener(v->inputDialog("رقم سري جديد","4 إلى 8 أرقام",s->{if(s.matches("\\d{4,8}"))changePin(s);else toast("4 إلى 8 أرقام");}));root.addView(ch);
  Button bk=btn("💾 تصدير نسخة احتياطية مشفرة",Color.WHITE,GREEN);bk.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/octet-stream");i.putExtra(Intent.EXTRA_TITLE,"mahfaza-backup.bin");startActivityForResult(i,REQ_BACKUP);});root.addView(bk);
  Button rb=btn("استعادة نسخة احتياطية",Color.WHITE,GREEN);rb.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");startActivityForResult(i,REQ_RESTORE_BK);});root.addView(rb);
  Button up=btn("🔄 التحقق من التحديثات",Color.WHITE,GREEN);up.setOnClickListener(v->new Thread(()->checkUpdate(true)).start());root.addView(up);
  root.addView(tv("سجل المحاولات الخاطئة:\n"+(sp.getString("faillog","").isEmpty()?"لا شيء":sp.getString("faillog","")),13,DARK,false));
  root.addView(tv("تنبيه مهم: لو نسيت الرقم السري أو مسحت التطبيق من غير نسخة احتياطية، الملفات المشفرة لا يمكن استرجاعها. الاستيراد ينقل الملف ويحذف الأصل من المعرض قدر ما يسمح أندرويد.",13,0xFF8B2E2E,false));
  Button back=btn("رجوع للخزنة",GREEN,Color.WHITE);back.setOnClickListener(v->showVault());root.addView(back);
  root.addView(tv("محفظة خاصة 3.0 • صنع بواسطة محمد جمعة",12,0xFF8A978D,false));setContentView(sv);}
 void fingerprint(){try{BiometricPrompt bp=new BiometricPrompt.Builder(this).setTitle("بصمة الإصبع").setSubtitle("تفعيل فتح الخزنة بالبصمة").setNegativeButton("إلغاء",getMainExecutor(),(d,w)->{}).build();
  bp.authenticate(new CancellationSignal(),getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){sp.edit().putBoolean("bio",true).apply();toast("اتفعّلت البصمة ✅");settings();}
   public void onAuthenticationError(int c,CharSequence m){toast("البصمة: "+m);}});}catch(Exception e){toast("البصمة غير متاحة على هذا الهاتف");}}
 void changePin(String np){ex.execute(()->{try{for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);File f=new File(vaultDir,o.optString("file"));File t=decryptToTemp(f);File nf=new File(vaultDir,o.optString("file")+".new");try(InputStream in=new FileInputStream(t)){encryptStream(in,nf,np);}t.delete();f.delete();nf.renameTo(f);}
   pin=np;setPin(np);runOnUiThread(()->toast("اتغيّر الرقم السري ✅"));}catch(Exception e){runOnUiThread(()->toast("تعذر التغيير"));}});}
 // ---------- Import / backup ----------

 // ---------- Gallery picker (MediaStore, deletable URIs) ----------
 void requestGallery(){List<String> need=new ArrayList<>();
  if(Build.VERSION.SDK_INT>=33){if(checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES)!=0)need.add(android.Manifest.permission.READ_MEDIA_IMAGES);
   if(checkSelfPermission(android.Manifest.permission.READ_MEDIA_VIDEO)!=0)need.add(android.Manifest.permission.READ_MEDIA_VIDEO);}
  else if(checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)!=0)need.add(android.Manifest.permission.READ_EXTERNAL_STORAGE);
  if(need.isEmpty())showGallery();else{suppressLock=true;requestPermissions(need.toArray(new String[0]),REQ_PERM);}}
 public void onRequestPermissionsResult(int req,String[] perms,int[] res){super.onRequestPermissionsResult(req,perms,res);suppressLock=false;
  if(req==REQ_PERM){boolean ok=res.length>0;for(int r:res)if(r!=0)ok=false;
   if(ok)showGallery();else new AlertDialog.Builder(this).setTitle("محتاج إذن المعرض").setMessage("من غير إذن الصور والفيديوهات التطبيق مش هيشوف المعرض ولا يقدر يخفي حاجة. فعّل الإذن من إعدادات التطبيق ثم حاول تاني.").setPositiveButton("فتح الإعدادات",(d,w)->{suppressLock=true;startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}).setNegativeButton("إلغاء",null).show();}}
 void showGallery(){selected.clear();galleryMeta.clear();
  ScrollView sv=new ScrollView(this);LinearLayout root=col();sv.addView(root);
  root.addView(tv("اختر الصور والفيديوهات للإخفاء",22,GREEN,true));
  root.addView(tv("اضغط على العنصر لتحديده، ثم «إخفاء المحدد». هيتنقل مشفراً للخزنة، وأندرويد هيطلب موافقتك على حذف الأصل من المعرض.",13,0xFF5A6B5E,false));
  hideBtn=btn("إخفاء المحدد (0)",GREEN,Color.WHITE);hideBtn.setOnClickListener(v->{if(selected.isEmpty())toast("اختر صورة أو فيديو الأول");else importSelected();});root.addView(hideBtn);
  GridLayout grid=new GridLayout(this);grid.setColumnCount(3);root.addView(grid);
  Button back=btn("رجوع للخزنة",Color.WHITE,GREEN);back.setOnClickListener(v->showVault());root.addView(back);
  setContentView(sv);
  ex.execute(()->{List<Object[]> rows=new ArrayList<>();
   for(boolean video:new boolean[]{false,true}){Uri base=video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
    String[] proj={MediaStore.MediaColumns._ID,MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.MIME_TYPE,MediaStore.MediaColumns.SIZE,MediaStore.MediaColumns.DATE_ADDED};
    try(Cursor c=getContentResolver().query(base,proj,null,null,MediaStore.MediaColumns.DATE_ADDED+" DESC")){int shown=0;
     while(c!=null&&c.moveToNext()&&shown<400){long id=c.getLong(0);Uri u=ContentUris.withAppendedId(base,id);
      rows.add(new Object[]{u,c.getString(1),c.getString(2),c.getLong(3),c.getLong(4),video});shown++;}}catch(Exception e){}}
   Collections.sort(rows,(a,b)->Long.compare((Long)b[4],(Long)a[4]));
   runOnUiThread(()->{if(rows.isEmpty())root.addView(tv("المعرض فاضي أو الإذن مش مفعّل. اتأكد من إذن الصور والفيديوهات في إعدادات التطبيق.",15,0xFF8B2E2E,false));
    for(Object[] r:rows){Uri u=(Uri)r[0];String name=r[1]==null?"ملف":(String)r[1];String type=r[2]==null?((Boolean)r[5]?"video/*":"image/*"):(String)r[2];
     galleryMeta.put(u.toString(),new String[]{name,type,String.valueOf(r[3])});
     LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.setPadding(dp(3),dp(3),dp(3),dp(3));
     ImageView iv=new ImageView(this);iv.setLayoutParams(new LinearLayout.LayoutParams(dp(105),dp(105)));iv.setScaleType(ImageView.ScaleType.CENTER_CROP);iv.setBackgroundColor(0xFFDCE5DC);
     if((Boolean)r[5])iv.setImageResource(android.R.drawable.ic_media_play);
     ex.execute(()->{try{Bitmap bm=getContentResolver().loadThumbnail(u,new android.util.Size(240,240),null);runOnUiThread(()->iv.setImageBitmap(bm));}catch(Exception e){}});
     cell.addView(iv);TextView nm=tv(((Boolean)r[5]?"🎬 ":"🖼 ")+name,10,DARK,false);nm.setMaxLines(1);nm.setEllipsize(TextUtils.TruncateAt.END);cell.addView(nm);
     cell.setOnClickListener(v->{if(selected.contains(u.toString())){selected.remove(u.toString());cell.setBackgroundColor(0);}else{selected.add(u.toString());cell.setBackgroundColor(GOLD);}hideBtn.setText("إخفاء المحدد ("+selected.size()+")");});
     grid.addView(cell);}});});}
 void importSelected(){List<Uri> uris=new ArrayList<>();for(String s:selected)uris.add(Uri.parse(s));
  ProgressDialog pd=new ProgressDialog(this);pd.setTitle("جاري الإخفاء والتشفير");pd.setMessage("0 / "+uris.size());pd.setCancelable(false);pd.show();
  ex.execute(()->{List<Uri> done=new ArrayList<>();List<String> errors=new ArrayList<>();int i=0;
   for(Uri u:uris){i++;int fi=i;runOnUiThread(()->pd.setMessage(fi+" / "+uris.size()));
    try{importOne(u);done.add(u);}catch(Exception e){errors.add((galleryMeta.containsKey(u.toString())?galleryMeta.get(u.toString())[0]:u.toString())+": "+(e.getMessage()==null?e.toString():e.getMessage()));}}
   runOnUiThread(()->{pd.dismiss();
    if(!errors.isEmpty())new AlertDialog.Builder(this).setTitle("فيه عناصر ما اتخفتش").setMessage(String.join("\n",errors)).setPositiveButton("تمام",null).show();
    if(done.isEmpty()){toast("ما اتخفى أي عنصر");showGallery();return;}
    pendingDelete=done;requestDelete(done);});});}
 void requestDelete(List<Uri> uris){
  if(Build.VERSION.SDK_INT>=30){try{suppressLock=true;
    PendingIntent pi=MediaStore.createDeleteRequest(getContentResolver(),uris);
    startIntentSenderForResult(pi.getIntentSender(),REQ_DELETE,null,0,0,0);return;}
   catch(Exception e){suppressLock=false;}}
  int gone=0;for(Uri u:uris){try{if(getContentResolver().delete(u,null,null)>0)gone++;}catch(Exception e){}}
  verifyDeleted(gone);}
 void verifyDeleted(int approved){ex.execute(()->{int gone=0,remain=0;for(Uri u:pendingDelete){
    boolean exists=false;try(Cursor c=getContentResolver().query(u,new String[]{MediaStore.MediaColumns._ID},null,null,null)){exists=c!=null&&c.moveToFirst();}catch(Exception e){exists=false;}
    if(exists)remain++;else gone++;}
   int g=gone,r=remain;runOnUiThread(()->{suppressLock=false;
    if(r==0)toast("اتخفى "+g+" عنصر واختفى من المعرض نهائياً ✅");
    else new AlertDialog.Builder(this).setTitle("لسه في المعرض").setMessage("اتنقل للخزنة "+pendingDelete.size()+" عنصر، لكن "+r+" لسه ظاهر في المعرض لأن حذف الأصل ما اتوافقش عليه. اخفِه تاني ووافق على الحذف، أو احذف الأصل بنفسك من المعرض.").setPositiveButton("تمام",null).show();
    showVault();});});}
 protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);
  if(req==REQ_DELETE){verifyDeleted(res==RESULT_OK?pendingDelete.size():0);return;}
  suppressLock=false;if(res!=RESULT_OK||data==null){if(vaultOpen)showVault();return;}
  if(req==REQ_IMPORT){List<Uri> uris=new ArrayList<>();if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());
   toast("جاري الإخفاء والتشفير…");ex.execute(()->{List<Uri> done=new ArrayList<>();List<String> errs=new ArrayList<>();for(Uri u:uris){try{importOne(u);done.add(u);}catch(Exception e){errs.add(String.valueOf(e.getMessage()));}}
   runOnUiThread(()->{if(!errs.isEmpty())toast("فشل "+errs.size()+": "+errs.get(0));if(done.isEmpty())showVault();else{pendingDelete=done;requestDelete(done);}});});}
  else if(req==REQ_BACKUP){Uri u=data.getData();ex.execute(()->{try{JSONObject bk=new JSONObject();bk.put("app","mahfaza");bk.put("salt",sp.getString("salt",""));bk.put("meta",items);JSONObject files=new JSONObject();
    for(int i=0;i<items.length();i++){JSONObject o=items.optJSONObject(i);files.put(o.optString("file"),Base64.getEncoder().encodeToString(readAll(new File(vaultDir,o.optString("file")))));}
    bk.put("files",files);try(OutputStream out=getContentResolver().openOutputStream(u)){out.write(bk.toString().getBytes(StandardCharsets.UTF_8));}
    runOnUiThread(()->toast("اتصدّرت النسخة المشفرة ✅"));}catch(Exception e){runOnUiThread(()->toast("تعذر التصدير"));}});}
  else if(req==REQ_RESTORE_BK){Uri u=data.getData();ex.execute(()->{try{ByteArrayOutputStream o=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(u)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)o.write(b,0,n);}
    JSONObject bk=new JSONObject(o.toString("UTF-8"));if(!"mahfaza".equals(bk.optString("app")))throw new Exception("bad");
    sp.edit().putString("salt",bk.optString("salt")).apply();items=bk.optJSONArray("meta");JSONObject files=bk.optJSONObject("files");
    Iterator<String> it=files.keys();while(it.hasNext()){String k=it.next();writeAll(new File(vaultDir,k),Base64.getDecoder().decode(files.optString(k)));}
    saveMeta();runOnUiThread(()->{toast("اتستعادت النسخة ✅");showVault();});}catch(Exception e){runOnUiThread(()->toast("ملف نسخة غير صالح"));}});}}
 void importOne(Uri u)throws Exception{String[] gm=galleryMeta.get(u.toString());
  String name=gm!=null?gm[0]:"file",type=gm!=null?gm[1]:getContentResolver().getType(u);
  if(type==null||!(type.startsWith("image/")||type.startsWith("video/")))throw new IOException("مش صورة ولا فيديو");
  if(gm==null)try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(i>=0&&c.getString(i)!=null)name=c.getString(i);}}
  if(pin==null||pin.isEmpty())throw new IOException("الخزنة مقفولة، افتحها برقمك السري الأول");
  String fn=UUID.randomUUID()+".enc";File dest=new File(vaultDir,fn);
  long size=0;try(InputStream in=getContentResolver().openInputStream(u)){if(in==null)throw new IOException("مش قادر أقرأ الملف");
   // count while encrypting via wrapper
   final long[] cnt={0};InputStream counting=new FilterInputStream(in){public int read(byte[] b,int o,int l)throws IOException{int n=super.read(b,o,l);if(n>0)cnt[0]+=n;return n;}};
   encryptStream(counting,dest,pin);size=cnt[0];}
  catch(Exception e){dest.delete();throw e;}
  if(size<=0||dest.length()<=2){dest.delete();throw new IOException("الملف فاضي أو ما اتنسخش");}
  JSONObject it=new JSONObject();it.put("name",name);it.put("type",type);it.put("file",fn);it.put("size",size);it.put("album",album.equals("الكل")?"عام":album);it.put("date",System.currentTimeMillis());items.put(it);saveMeta();}
 // ---------- Update ----------
 void checkUpdate(boolean manual){try{HttpURLConnection c=(HttpURLConnection)new URL("https://moalkabo.github.io/mahfaza/version.json").openConnection();c.setConnectTimeout(8000);
   String s=new String(readAll(c.getInputStream()),StandardCharsets.UTF_8);JSONObject j=new JSONObject(s);
   if(j.optInt("versionCode")>3){String url=j.optString("apk");runOnUiThread(()->new AlertDialog.Builder(this).setTitle("تحديث جديد "+j.optString("version")).setMessage("ينزّل ويتثبّت من داخل التطبيق.").setPositiveButton("حدّث الآن",(d,w)->downloadUpdate(url)).setNegativeButton("بعدين",null).show());}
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
