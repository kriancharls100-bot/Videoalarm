package com.videoalarm;
import android.app.*; import android.content.*; import android.media.*; import android.net.Uri; import android.os.*;
import org.json.*; import java.util.*;

public class RingService extends Service {
  static long current;
  final ArrayDeque<Long> queue=new ArrayDeque<>();
  MediaPlayer player; Vibrator vib;
  public IBinder onBind(Intent i){return null;}
  public int onStartCommand(Intent i,int flags,int startId){
    if(i==null){stopSelf();return START_NOT_STICKY;}
    if("stop".equals(i.getAction())){
      quiet();Long n=queue.poll();current=n==null?0:n;
      if(current==0)stopSelf();else ring();
      return START_NOT_STICKY;
    }
    long id=i.getLongExtra("id",0),now=System.currentTimeMillis()+1000;
    JSONObject o=Store.get(this,id);
    if(o!=null){
      boolean changed=false;
      if(o.optLong("snooze")>0&&o.optLong("snooze")<=now){Store.set(o,"snooze",0);changed=true;}
      if(o.optLong("next")>0&&o.optLong("next")<=now){
        long n=o.optBoolean("alarm")&&o.optInt("days")==0||!o.optBoolean("alarm")&&o.optInt("rep")==0?0:Store.next(o,now);
        Store.set(o,"next",n);Store.set(o,"on",n>0);changed=true;
      }
      if(changed)Store.put(this,o);
    }
    boolean idle=current==0;
    if(o!=null){if(idle)current=id;else if(current!=id&&!queue.contains(id))queue.add(id);}
    startForeground(1,note());
    if(current==0)stopSelf();else if(idle)ring();
    return START_NOT_STICKY;
  }
  Intent screen(){return new Intent(this,RingActivity.class).putExtra("id",current).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
  Notification note(){
    NotificationChannel ch=new NotificationChannel("ring","Alarms",NotificationManager.IMPORTANCE_HIGH);
    ch.setSound(null,null);getSystemService(NotificationManager.class).createNotificationChannel(ch);
    PendingIntent pi=PendingIntent.getActivity(this,1,screen(),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    JSONObject o=Store.get(this,current);
    return new Notification.Builder(this,"ring").setSmallIcon(R.drawable.icon_fg).setContentTitle(o==null?"Alarm":o.optString("name","Alarm"))
      .setContentText("Tap to open").setCategory(Notification.CATEGORY_ALARM).setContentIntent(pi).setFullScreenIntent(pi,true).setOngoing(true).build();
  }
  void ring(){
    quiet();
    getSystemService(NotificationManager.class).notify(1,note());
    JSONObject o=Store.get(this,current);int s=o==null?0:o.optInt("sound");
    AudioAttributes aa=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
    if(s<3)try{
      int type=s==1?RingtoneManager.TYPE_NOTIFICATION:s==2?RingtoneManager.TYPE_RINGTONE:RingtoneManager.TYPE_ALARM;
      player=new MediaPlayer();player.setAudioAttributes(aa);player.setDataSource(this,RingtoneManager.getDefaultUri(type));
      player.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);player.setLooping(true);player.prepare();player.start();
    }catch(Exception e){android.util.Log.e("alarm","sound",e);}
    vib=getSystemService(Vibrator.class);vib.vibrate(VibrationEffect.createWaveform(new long[]{0,600,600},0),aa);
    try{startActivity(screen());}catch(Exception e){android.util.Log.e("alarm","screen",e);}
  }
  void quiet(){if(player!=null){player.release();player=null;}if(vib!=null)vib.cancel();}
  public void onDestroy(){quiet();current=0;}
}
