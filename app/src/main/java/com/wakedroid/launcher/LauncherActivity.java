package com.wakedroid.launcher;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.widget.*;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LauncherActivity extends Activity {
 private static final int PICK_GAME=1001;
 private static final int PICK_BACKGROUND=1002;
 private MediaPlayer backgroundPlayer;
 private Surface backgroundSurface;
 private static final int MAX_SCAN_DEPTH=24;
 private static final int MAX_SCAN_DOCUMENTS=20000;
 private final ExecutorService folderWorker=Executors.newSingleThreadExecutor();
 private final Handler mainHandler=new Handler(Looper.getMainLooper());
 private TextView folderStatus;
 private volatile boolean folderValid;

 @Override protected void onCreate(Bundle s){
  super.onCreate(s);
  getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
  getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|android.view.View.SYSTEM_UI_FLAG_FULLSCREEN|android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE|android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
  setContentView(R.layout.activity_main);
  loadArtwork();
  folderStatus=findViewById(R.id.folder_status);refreshFolder();
  findViewById(R.id.btn_folder).setOnClickListener(v->chooseFolder());
  findViewById(R.id.btn_play).setOnClickListener(v->launchGame());
  findViewById(R.id.btn_settings).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.resolution_value).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.fps_value).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.renderer_value).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.btn_video).setOnClickListener(v->showBackgroundOptions());
  TextureView video=findViewById(R.id.gameplay_video);
  video.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
   @Override public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height){
    String saved=getPreferences(MODE_PRIVATE).getString("background_uri","");
    String type=getPreferences(MODE_PRIVATE).getString("background_type","image");
    if("video".equals(type)&&!saved.isEmpty())startBackgroundVideo(Uri.parse(saved),surface);
   }
   @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height){}
   @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface){stopBackgroundVideo();return true;}
   @Override public void onSurfaceTextureUpdated(SurfaceTexture surface){}
  });
  if(video.isAvailable()){
   String saved=getPreferences(MODE_PRIVATE).getString("background_uri","");
   String type=getPreferences(MODE_PRIVATE).getString("background_type","image");
   if("video".equals(type)&&!saved.isEmpty())startBackgroundVideo(Uri.parse(saved),video.getSurfaceTexture());
  }
  findViewById(R.id.btn_controls).setOnClickListener(v->startActivity(new Intent(this,ControlsEditorActivity.class)));
  findViewById(R.id.btn_logs).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("RUNTIME LOG").setMessage(NativeBridge.diagnostic(this)).setPositiveButton("CLOSE",null).show());
  // Prepare the runtime on the first app launch; game-folder selection stays independent.
  RuntimeAutoSetup.start(this);
 }

 private void loadArtwork(){
  ImageView background=findViewById(R.id.gameplay_background);
  ImageView logo=findViewById(R.id.alanwake_logo);
  TextView hint=findViewById(R.id.background_hint);
  String savedBackground=getPreferences(MODE_PRIVATE).getString("background_uri","");
  String savedType=getPreferences(MODE_PRIVATE).getString("background_type","image");
  boolean hasBackground=false;
  if(!savedBackground.isEmpty() && "image".equals(savedType))
   hasBackground=loadBackgroundUri(Uri.parse(savedBackground),background);
  if("video".equals(savedType) && !savedBackground.isEmpty()){
   background.setVisibility(android.view.View.INVISIBLE);
   findViewById(R.id.gameplay_video).setVisibility(android.view.View.VISIBLE);
   hasBackground=true;
  }
  if(!hasBackground && !savedBackground.isEmpty() && "image".equals(savedType)){
   getPreferences(MODE_PRIVATE).edit().remove("background_uri").putString("background_type","image").apply();
  }
  if(!hasBackground && !"video".equals(savedType))hasBackground=loadAssetImage("alanwake/background_gameplay.jpg",background);
  if(hint!=null)hint.setVisibility(hasBackground?android.view.View.GONE:android.view.View.VISIBLE);
  if(!loadAssetImage("alanwake/logo_alanwake.png",logo)){
   logo.setImageResource(R.drawable.aw_logo_placeholder);
  }
 }

 private boolean loadAssetImage(String assetPath,ImageView target){
  try{
   android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
   int targetWidth=Math.max(1,metrics.widthPixels);
   int targetHeight=Math.max(1,metrics.heightPixels);
   BitmapFactory.Options bounds=new BitmapFactory.Options();
   bounds.inJustDecodeBounds=true;
   try(InputStream input=getAssets().open(assetPath)){BitmapFactory.decodeStream(input,null,bounds);}
   if(bounds.outWidth<=0||bounds.outHeight<=0)return false;
   BitmapFactory.Options options=new BitmapFactory.Options();
   options.inSampleSize=1;
   while(bounds.outWidth/(options.inSampleSize*2)>=targetWidth &&
         bounds.outHeight/(options.inSampleSize*2)>=targetHeight) options.inSampleSize*=2;
   options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
   try(InputStream input=getAssets().open(assetPath)){
    android.graphics.Bitmap bitmap=BitmapFactory.decodeStream(input,null,options);
    if(bitmap==null)return false;
    target.setImageBitmap(bitmap);
    return true;
   }
  }catch(IOException|RuntimeException ignored){
   return false;
  }
 }

 private void showBackgroundOptions(){
  String[] options={"Pilih foto","Pilih video","Gunakan background bawaan"};
  new AlertDialog.Builder(this).setTitle("CHANGE BACKGROUND")
   .setItems(options,(dialog,which)->{
    if(which==0)chooseBackground("image");
    else if(which==1)chooseBackground("video");
    else resetBackground();
   }).show();
 }

 private String guessMediaMime(Uri uri){
  String name=null;
  try(Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
   if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
  }catch(Exception ignored){}
  if(name==null)return null;
  String lower=name.toLowerCase(java.util.Locale.ROOT);
  if(lower.endsWith(".mp4")||lower.endsWith(".m4v"))return "video/mp4";
  if(lower.endsWith(".webm"))return "video/webm";
  if(lower.endsWith(".mkv"))return "video/x-matroska";
  if(lower.endsWith(".jpg")||lower.endsWith(".jpeg"))return "image/jpeg";
  if(lower.endsWith(".png"))return "image/png";
  if(lower.endsWith(".webp"))return "image/webp";
  return null;
 }

 private void chooseBackground(String type){
  Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT);
  picker.addCategory(Intent.CATEGORY_OPENABLE);
  picker.setType(type.equals("video")?"video/*":"image/*");
  picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  startActivityForResult(picker,PICK_BACKGROUND);
 }

 private void resetBackground(){
  stopBackgroundVideo();
  getPreferences(MODE_PRIVATE).edit().remove("background_uri").putString("background_type","image").apply();
  findViewById(R.id.gameplay_video).setVisibility(android.view.View.GONE);
  ImageView image=findViewById(R.id.gameplay_background);
  image.setVisibility(android.view.View.VISIBLE);
  boolean loaded=loadAssetImage("alanwake/background_gameplay.jpg",image);
  TextView hint=findViewById(R.id.background_hint);
  if(hint!=null)hint.setVisibility(loaded?android.view.View.GONE:android.view.View.VISIBLE);
  Toast.makeText(this,"Background bawaan dipulihkan",Toast.LENGTH_SHORT).show();
 }

 private void startBackgroundVideo(Uri uri,SurfaceTexture texture){
  stopBackgroundVideo();
  try{
   backgroundSurface=new Surface(texture);
   backgroundPlayer=new MediaPlayer();
   backgroundPlayer.setDataSource(this,uri);
   backgroundPlayer.setSurface(backgroundSurface);
   backgroundPlayer.setLooping(true);
   backgroundPlayer.setVolume(0f,0f);
   backgroundPlayer.setOnPreparedListener(player->{
    player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
    player.start();
   });
   backgroundPlayer.setOnErrorListener((player,what,extra)->{
    stopBackgroundVideo();
    resetBackground();
    Toast.makeText(this,"Video tidak didukung atau izin file sudah dicabut. Background bawaan dipulihkan.",Toast.LENGTH_LONG).show();
    return true;
   });
   backgroundPlayer.prepareAsync();
  }catch(Exception e){
   stopBackgroundVideo();
   resetBackground();
   Toast.makeText(this,"Tidak bisa membuka video. Background bawaan dipulihkan.",Toast.LENGTH_LONG).show();
  }
 }

 private void stopBackgroundVideo(){
  if(backgroundPlayer!=null){
   try{backgroundPlayer.stop();}catch(Exception ignored){}
   try{backgroundPlayer.release();}catch(Exception ignored){}
   backgroundPlayer=null;
  }
  if(backgroundSurface!=null){backgroundSurface.release();backgroundSurface=null;}
 }

 // Decode large gallery photos close to screen resolution to avoid launcher OOM.
 private boolean loadBackgroundUri(Uri uri,ImageView target){
  try{
   android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
   int width=Math.max(1,metrics.widthPixels),height=Math.max(1,metrics.heightPixels);
   BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
   try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)return false;BitmapFactory.decodeStream(in,null,bounds);}
   if(bounds.outWidth<=0||bounds.outHeight<=0)return false;
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
   while(bounds.outWidth/(opts.inSampleSize*2)>=width && bounds.outHeight/(opts.inSampleSize*2)>=height)opts.inSampleSize*=2;
   opts.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
   try(InputStream in=getContentResolver().openInputStream(uri)){
    if(in==null)return false;android.graphics.Bitmap bitmap=BitmapFactory.decodeStream(in,null,opts);
    if(bitmap==null)return false;target.setImageBitmap(bitmap);return true;
   }
  }catch(Exception ignored){return false;}
 }

 private void chooseFolder(){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  startActivityForResult(i,PICK_GAME);
 }

 @Override protected void onActivityResult(int q,int result,Intent d){
  super.onActivityResult(q,result,d);
  if(result!=RESULT_OK||d==null||d.getData()==null)return;
  if(q==PICK_BACKGROUND){
   Uri selected=d.getData();
   try{getContentResolver().takePersistableUriPermission(selected,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
   catch(SecurityException e){Toast.makeText(this,"Tidak bisa menyimpan izin media: "+e.getMessage(),Toast.LENGTH_LONG).show();return;}
   String mime=getContentResolver().getType(selected);
   if(mime==null)mime=guessMediaMime(selected);
   if(mime!=null&&mime.startsWith("video/")){
    stopBackgroundVideo();
    getPreferences(MODE_PRIVATE).edit().putString("background_uri",selected.toString()).putString("background_type","video").apply();
    findViewById(R.id.gameplay_background).setVisibility(android.view.View.INVISIBLE);
    TextureView video=findViewById(R.id.gameplay_video);video.setVisibility(android.view.View.VISIBLE);
    if(video.isAvailable())startBackgroundVideo(selected,video.getSurfaceTexture());
    TextView hint=findViewById(R.id.background_hint);if(hint!=null)hint.setVisibility(android.view.View.GONE);
    Toast.makeText(this,"Video background disimpan",Toast.LENGTH_SHORT).show();
   }else if(mime!=null&&mime.startsWith("image/")){
    stopBackgroundVideo();
    TextureView video=findViewById(R.id.gameplay_video);video.setVisibility(android.view.View.GONE);
    ImageView image=findViewById(R.id.gameplay_background);image.setVisibility(android.view.View.VISIBLE);
    if(loadBackgroundUri(selected,image)){
     getPreferences(MODE_PRIVATE).edit().putString("background_uri",selected.toString()).putString("background_type","image").apply();
     TextView hint=findViewById(R.id.background_hint);if(hint!=null)hint.setVisibility(android.view.View.GONE);
     Toast.makeText(this,"Foto background disimpan",Toast.LENGTH_SHORT).show();
    }else Toast.makeText(this,"Foto tidak bisa dibuka. Coba gambar lain.",Toast.LENGTH_LONG).show();
   }else Toast.makeText(this,"Format media tidak didukung",Toast.LENGTH_LONG).show();
   return;
  }
  if(q!=PICK_GAME)return;
  Uri u=d.getData();
  try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
  catch(SecurityException e){Toast.makeText(this,"SAF: "+e.getMessage(),Toast.LENGTH_LONG).show();return;}
  getPreferences(MODE_PRIVATE).edit().putString("game_uri",u.toString()).apply();
  refreshFolder();
 }

 private void refreshFolder(){
  String selected=getPreferences(MODE_PRIVATE).getString("game_uri","");
  folderValid=false;
  if(selected.isEmpty()){
   folderStatus.setText("GAME FOLDER: NOT SELECTED");
   return;
  }
  folderStatus.setText("GAME FOLDER: CHECKING...");
  Uri tree=Uri.parse(selected);
  folderWorker.execute(()->{
   boolean valid=false;
   String error=null;
   try{valid=containsAlanWakeExe(tree);}
   catch(Exception e){error=e.getMessage();}
   final boolean found=valid;
   final String failure=error;
   mainHandler.post(()->{
    String current=getPreferences(MODE_PRIVATE).getString("game_uri","");
    if(!selected.equals(current)||isFinishing())return;
    folderValid=found;
    if(found)folderStatus.setText("GAME FOLDER: ALANWAKE.EXE FOUND");
    else if(failure!=null)folderStatus.setText("GAME FOLDER: CANNOT READ");
    else folderStatus.setText("GAME FOLDER: ALANWAKE.EXE NOT FOUND");
   });
  });
 }

 private boolean containsAlanWakeExe(Uri tree) throws Exception{
  String rootId=DocumentsContract.getTreeDocumentId(tree);
  return scanForExecutable(tree,rootId,0,new HashSet<>(),new int[]{0});
 }

 // SAF providers can expose AlanWake.exe below a nested install directory.
 // Bound depth and total documents, and track IDs to avoid provider cycles.
 private boolean scanForExecutable(Uri tree,String parentId,int depth,
                                   Set<String> visited,int[] scanned) throws Exception{
  if(depth>MAX_SCAN_DEPTH)throw new IllegalStateException("Folder game terlalu dalam untuk dipindai");
  if(!visited.add(parentId))return false;
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parentId);
  String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE};
  try(Cursor cursor=getContentResolver().query(children,columns,null,null,null)){
   if(cursor==null)throw new IllegalStateException("SAF provider returned no cursor");
   while(cursor.moveToNext()){
    if(++scanned[0]>MAX_SCAN_DOCUMENTS)
     throw new IllegalStateException("Folder game terlalu besar untuk dipindai (batas 20.000 item)");
    String id=cursor.getString(0);
    String name=cursor.getString(1);
    String mime=cursor.getString(2);
    if(id==null||name==null)continue;
    boolean directory=DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
    if(!directory&&name.equalsIgnoreCase("AlanWake.exe")&&isSupportedPe(tree,id))return true;
    if(directory&&scanForExecutable(tree,id,depth+1,visited,scanned))return true;
   }
  }
  return false;
 }

 // Reject a renamed/non-Windows file before declaring the game folder valid.
 private boolean isSupportedPe(Uri tree,String documentId){
  Uri document=DocumentsContract.buildDocumentUriUsingTree(tree,documentId);
  long fileSize=-1;
  try(Cursor meta=getContentResolver().query(document,new String[]{OpenableColumns.SIZE},null,null,null)){
   if(meta!=null&&meta.moveToFirst()&&!meta.isNull(0))fileSize=meta.getLong(0);
  }catch(Exception ignored){}
  try(InputStream in=getContentResolver().openInputStream(document)){
   if(in==null)return false;
   byte[] dos=new byte[64];
   if(!readFully(in,dos)||dos[0]!='M'||dos[1]!='Z')return false;
   long offset=((long)dos[60]&255)|(((long)dos[61]&255)<<8)|(((long)dos[62]&255)<<16)|(((long)dos[63]&255)<<24);
   if(offset<64||offset>16L*1024*1024||!skipFully(in,offset-64))return false;
   byte[] pe=new byte[26];
   if(!readFully(in,pe)||pe[0]!='P'||pe[1]!='E'||pe[2]!=0||pe[3]!=0)return false;
   int machine=(pe[4]&255)|((pe[5]&255)<<8);
   int sections=(pe[6]&255)|((pe[7]&255)<<8);
   int optional=(pe[20]&255)|((pe[21]&255)<<8);
   int magic=(pe[24]&255)|((pe[25]&255)<<8);
   boolean x86=machine==0x014c&&magic==0x010b;
   boolean x64=machine==0x8664&&magic==0x020b;
   int minimum=x86?224:(x64?240:Integer.MAX_VALUE);
   if(sections<1||sections>96||optional<minimum||(!x86&&!x64))return false;
   long sectionTableEnd=offset+24L+optional+sections*40L;
   return fileSize<0||sectionTableEnd<=fileSize;
  }catch(Exception ignored){return false;}
 }

 private static boolean readFully(InputStream in,byte[] data)throws java.io.IOException{
  int offset=0;
  while(offset<data.length){int count=in.read(data,offset,data.length-offset);if(count<0)return false;if(count>0)offset+=count;}
  return true;
 }
 private static boolean skipFully(InputStream in,long amount)throws java.io.IOException{
  while(amount>0){long skipped=in.skip(amount);if(skipped>0){amount-=skipped;continue;}if(in.read()<0)return false;amount--; }
  return true;
 }
 private void launchGame(){
  String u=getPreferences(MODE_PRIVATE).getString("game_uri","");
  if(u.isEmpty()){Toast.makeText(this,"Pilih folder game dulu",Toast.LENGTH_SHORT).show();return;}
  if(!folderValid){
   Toast.makeText(this,"Folder belum tervalidasi. Pilih folder yang berisi AlanWake.exe.",Toast.LENGTH_LONG).show();
   refreshFolder();
   return;
  }
  Intent i=new Intent(this,GameActivity.class);i.putExtra("game_uri",u);startActivity(i);
 }

 @Override protected void onPause(){
  if(backgroundPlayer!=null && backgroundPlayer.isPlaying())backgroundPlayer.pause();
  super.onPause();
 }

 @Override protected void onResume(){
  super.onResume();
  if(backgroundPlayer!=null){
   try{backgroundPlayer.start();}catch(IllegalStateException ignored){}
  }
 }

 @Override protected void onDestroy(){
  stopBackgroundVideo();
  super.onDestroy();
  folderWorker.shutdownNow();
 }
}
