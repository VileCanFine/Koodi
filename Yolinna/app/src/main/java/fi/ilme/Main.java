package fi.ilme;
import android.app.Activity;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.hardware.Camera;
import java.util.*;
import java.io.*;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
public class Main extends Activity {
 Camera cam; SurfaceTexture tex; Handler h; FaceLandmarker face;
 volatile boolean busy; volatile int gen;
 volatile String status="Kamera käynnistyy";
 volatile Map<String,Float> values=new HashMap<>();
 public void onCreate(Bundle b){
 super.onCreate(b);HandlerThread t=new HandlerThread("ilme");t.start();h=new Handler(t.getLooper());setContentView(new Stage());
 if(checkSelfPermission("android.permission.CAMERA")!=0)requestPermissions(new String[]{"android.permission.CAMERA"},1);}
 public void onRequestPermissionsResult(int n,String[] p,int[] r){super.onRequestPermissionsResult(n,p,r);if(r.length>0&&r[0]==0)start();else status="Anna kameralupa asetuksista";}
 protected void onResume(){super.onResume();if(checkSelfPermission("android.permission.CAMERA")==0)start();}
 protected void onPause(){gen++;if(cam!=null){cam.setPreviewCallback(null);cam.release();cam=null;}if(tex!=null){tex.release();tex=null;}super.onPause();}
 protected void onDestroy(){h.post(()->{if(face!=null)face.close();h.getLooper().quitSafely();});super.onDestroy();}
 void start(){if(cam!=null)return;try{
 Camera.CameraInfo info=new Camera.CameraInfo();int i=0;
 for(;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==1)break;}
 cam=Camera.open(i);Camera.Parameters p=cam.getParameters();
 Camera.Size s=Collections.min(p.getSupportedPreviewSizes(),Comparator.comparingInt(a->Math.abs(a.width-640)+Math.abs(a.height-480)));
 p.setPreviewSize(s.width,s.height);p.setPreviewFormat(17);cam.setParameters(p);
 tex=new SurfaceTexture(false);cam.setPreviewTexture(tex);int g=++gen;
 cam.setPreviewCallback((d,c)->{if(busy||d==null)return;busy=true;byte[] data=d.clone();
 h.post(()->{try{if(g==gen)track(data,s.width,s.height,info.orientation);}catch(Exception e){status=e.toString();}finally{busy=false;}});});
 cam.startPreview();}catch(Exception e){status=e.toString();}}
 void track(byte[] d,int w,int ht,int angle){
 if(face==null)face=FaceLandmarker.createFromOptions(this,FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face.task").build()).setOutputFaceBlendshapes(true).build());
 ByteArrayOutputStream o=new ByteArrayOutputStream();new YuvImage(d,17,w,ht,null).compressToJpeg(new Rect(0,0,w,ht),85,o);
 byte[] a=o.toByteArray();Bitmap b=BitmapFactory.decodeByteArray(a,0,a.length);Matrix m=new Matrix();m.postRotate(angle);m.postScale(-1,1);
 Bitmap img=Bitmap.createBitmap(b,0,0,w,ht,m,true);var im=new BitmapImageBuilder(img).build();var r=face.detect(im);im.close();b.recycle();
 if(r.faceLandmarks().isEmpty()){status="Katso etukameraan";values=new HashMap<>();return;}
 Map<String,Float> v=new HashMap<>();for(var k:r.faceBlendshapes().get().get(0))v.put(k.categoryName(),k.score());
 var pts=r.faceLandmarks().get(0);var l=pts.get(33);var z=pts.get(263);
 v.put("tilt",(float)Math.toDegrees(Math.atan2(z.y()-l.y(),z.x()-l.x())));v.put("x",(pts.get(1).x()-.5f)*130);values=v;status="Seuranta päällä";}
 class Stage extends View {
 Paint p=new Paint(3);Canvas c;boolean tongue;Map<String,Float> v;
 Stage(){super(Main.this);}float f(String k){return v.getOrDefault(k,0f);}
 void oval(float x,float y,float a,float b,int col){p.setColor(col);c.drawOval(x-a,y-b,x+a,y+b,p);}
 void box(float x,float y,float w,float h,int col){p.setColor(col);c.drawRect(x,y,x+w,y+h,p);}
 void tri(int col,float...a){Path q=new Path();q.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)q.lineTo(a[i],a[i+1]);q.close();p.setColor(col);c.drawPath(q,p);}
 public boolean onTouchEvent(MotionEvent e){tongue=e.getActionMasked()!=1&&e.getActionMasked()!=3;return true;}
 protected void onDraw(Canvas canvas){
 c=canvas;v=values;c.drawColor(0xff171629);c.save();float scale=Math.min(getWidth()/400f,getHeight()/720f);c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
 int black=0xff191421,red=0xff982338,skin=0xffc7be9e,gold=0xffffd681;
 p.setShader(new LinearGradient(0,-360,0,190,0xff191831,0xff98556a,Shader.TileMode.CLAMP));c.drawRect(-200,-360,200,360,p);p.setShader(null);
 oval(90,-245,69,69,0xffffeabe);Random rand=new Random(1);for(int i=0;i<60;i++)oval(rand.nextInt(400)-200,rand.nextInt(200)-360,1,1,gold);
 for(int i=-3;i<=3;i++){int x=i*55,y=-150-rand.nextInt(90);box(x-24,y,48,350,black);tri(0xff35233b,x-30,y,x,y-62,x+30,y);for(int j=0;j<4;j++)box(x-4,y+12+j*32,8,16,gold);}
 oval(0,320,207,151,black);tri(red,-198,16,0,246,198,16,142,185,0,260,-142,185);oval(0,242,22,26,gold);oval(0,242,16,20,red);c.translate(f("x"),35);c.rotate(f("tilt"));
 for(int i:new int[]{-1,1}){tri(skin,100*i,-33,193*i,-80,110*i,69);tri(0xff996961,111*i,-20,172*i,-60,110*i,45);}
 oval(0,-27,135,166,black);oval(0,8,125,155,skin);oval(-53,-92,67,65,skin);oval(53,-92,67,65,skin);
 float jaw=Math.min(1,f("jawOpen")*1.6f);oval(0,95+jaw*17,78,67,skin);
 for(int i:new int[]{-1,1}){String side=i<0?"Right":"Left";float x=i*54,y=-29,eye=Math.max(1,19*(1-f("eyeBlink"+side)*1.3f)+8*f("eyeWide"+side));
 oval(x,y-7,47,44,0xff827875);oval(x,y,36,eye+3,black);oval(x,y,33,eye,0xffffedb8);
 float dx=i*10*(f("eyeLookOut"+side)-f("eyeLookIn"+side));oval(x+dx,y,Math.min(14,eye),Math.min(17,eye),0xff703f22);oval(x+dx,y,Math.min(8,eye),Math.min(11,eye),black);
 float by=-67-21*f("browOuterUp"+side)+13*f("browDown"+side);tri(black,i*13,by+19-17*f("browInnerUp"),i*64,by-16,i*97,by+2);oval(i*12,15,7,4,black);}
 float a=51+12*f("mouthSmileLeft")-19*f("mouthPucker"),b=5+40*jaw;if(tongue)b=38;
 oval(0,74+b/2,a+6,b+6,red);oval(0,74+b/2,a,b,black);
 for(int i:new int[]{-1,1})tri(0xffffe7ad,i*a*.45f,74-b*.24f,i*a*.75f,74-b*.24f,i*a*.55f,74+Math.min(26,b));
 if(tongue){oval(0,134,28,47,0xffda536b);box(-1,102,2,47,red);}
 c.restore();p.setTextAlign(Paint.Align.CENTER);p.setTextSize(15*scale);p.setColor(Color.WHITE);c.drawText(status,getWidth()/2f,43*scale,p);c.drawText("Pidä näyttöä painettuna: kieli ulos",getWidth()/2f,getHeight()-38*scale,p);postInvalidateDelayed(40);}
 }
}