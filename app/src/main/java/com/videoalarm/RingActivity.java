package com.videoalarm;
import android.app.*; import android.content.*; import android.net.Uri; import android.os.*; import android.widget.*;
import org.json.*;

public class RingActivity extends Activity {
  protected void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);getWindow().addFlags(128);show();}
  protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);show();}
  public void onBackPressed(){if(RingService.current==0)finish();}
  void show(){
    long id=getIntent().getLongExtra("id",0);JSONObject o=Store.get(this,id);
    if(o==null||RingService.current!=id){finish();return;}
    LinearLayout v=MainActivity.column(this);v.setGravity(17);
    MainActivity.text(this,v,String.format("%02d:%02d",o.optInt("h"),o.optInt("m")),56);MainActivity.text(this,v,o.optString("name"),28);
    MainActivity.button(this,v,"OK",()->{stopRing();play(o.optString("video"));});
    for(int min:new int[]{5,10})MainActivity.button(this,v,"Snooze "+min+" minutes",()->{
      JSONObject x=Store.get(this,id);if(x!=null){Store.set(x,"snooze",System.currentTimeMillis()+min*60000L);Store.set(x,"on",true);Store.put(this,x);}
      stopRing();finish();
    });
    setContentView(v);
  }
  void stopRing(){RingService.current=0;startService(new Intent(this,RingService.class).setAction("stop"));}
  void play(String uri){
    JSONArray all=Store.list(this,"videos");
    if(uri.equals("random"))uri=all.length()==0?"":all.optJSONObject((int)(Math.random()*all.length())).optString("uri");
    if(uri.isEmpty()){finish();return;}
    FrameLayout f=new FrameLayout(this);VideoView vv=new VideoView(this);f.addView(vv,new FrameLayout.LayoutParams(-1,-2,17));setContentView(f);
    MediaController mc=new MediaController(this);mc.setAnchorView(vv);vv.setMediaController(mc);
    vv.setOnErrorListener((m,a,b)->{Toast.makeText(this,"Cannot play this video",1).show();finish();return true;});
    vv.setOnCompletionListener(m->finish());vv.setVideoURI(Uri.parse(uri));vv.start();
  }
}
