package com.wakedroid.launcher;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.widget.*;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LauncherActivity extends Activity {
 private static final int PICK_GAME=1001;
 private static final int MAX_SCAN_DEPTH=24;
 private static final int MAX_SCAN_DOCUMENTS=20000;
 private final ExecutorService folderWorker=Executors.newSingleThreadExecutor();
 private final Handler mainHandler=new Handler(Looper.getMainLooper());
 private TextView folderStatus;
 private volatile boolean folderValid;

 @Override protected void onCreate(Bundle s){
  super.onCreate(s);setContentView(R.layout.activity_main);
  folderStatus=findViewById(R.id.folder_status);refreshFolder();
  findViewById(R.id.btn_folder).setOnClickListener(v->chooseFolder());
  findViewById(R.id.btn_play).setOnClickListener(v->launchGame());
  findViewById(R.id.btn_settings).setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
  findViewById(R.id.btn_logs).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("RUNTIME LOG").setMessage(NativeBridge.diagnostic(this)).setPositiveButton("CLOSE",null).show());
 }

 private void chooseFolder(){
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
  startActivityForResult(i,PICK_GAME);
 }

 @Override protected void onActivityResult(int q,int result,Intent d){
  super.onActivityResult(q,result,d);
  if(q!=PICK_GAME||result!=RESULT_OK||d==null||d.getData()==null)return;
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
    if(!directory&&name.equalsIgnoreCase("AlanWake.exe"))return true;
    if(directory&&scanForExecutable(tree,id,depth+1,visited,scanned))return true;
   }
  }
  return false;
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

 @Override protected void onDestroy(){
  super.onDestroy();
  folderWorker.shutdownNow();
 }
}
