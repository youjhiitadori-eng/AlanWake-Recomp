package com.wakedroid.launcher;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.database.Cursor;
import java.io.*;
public final class FolderImporter {
 private static final long LIMIT=16L*1024*1024*1024;
 private static long total;
 public static synchronized File importGame(Context c,Uri tree)throws IOException{
  File root=new File(c.getFilesDir(),"game");root.mkdirs();total=0;
  String id=DocumentsContract.getTreeDocumentId(tree);
  copy(c,tree,id,root,0);
  File f=findExe(root);if(f==null)throw new IOException("AlanWake.exe tidak ditemukan");return f;
 }
 private static void copy(Context c,Uri tree,String parent,File out,int depth)throws IOException{
  if(depth>20)throw new IOException("Folder terlalu dalam");
  Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);
  try(Cursor cur=c.getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
   if(cur==null)throw new IOException("Tidak bisa membaca SAF");
   while(cur.moveToNext()){
    String id=cur.getString(0),name=cur.getString(1),mime=cur.getString(2);
    if(name==null||name.contains("/")||name.equals(".")||name.equals(".."))throw new IOException("Nama tidak aman");
    File dest=new File(out,name);
    if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){dest.mkdirs();copy(c,tree,id,dest,depth+1);}
    else{
     Uri doc=DocumentsContract.buildDocumentUriUsingTree(tree,id);
     try(InputStream in=c.getContentResolver().openInputStream(doc);OutputStream os=new FileOutputStream(dest)){
      if(in==null)throw new IOException("File tidak bisa dibaca: "+name);
      byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){total+=n;if(total>LIMIT)throw new IOException("Import melebihi 16 GiB");os.write(b,0,n);}
     }
    }
   }
  }
 }
 private static File findExe(File dir){
  File[] a=dir.listFiles();if(a==null)return null;
  for(File f:a)if(f.isFile()&&f.getName().equalsIgnoreCase("AlanWake.exe"))return f;
  for(File f:a)if(f.isDirectory()){File e=findExe(f);if(e!=null)return e;}
  return null;
 }
}