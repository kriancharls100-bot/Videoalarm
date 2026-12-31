package com.videoalarm;
import android.app.*; import android.content.*; import android.net.Uri;
import org.json.*; import java.util.*;

class Store {
  static SharedPreferences p(Context c){return c.getSharedPreferences("s",0);}
  static JSONArray list(Context c,String k){try{return new JSONArray(p(c).getString(k,"[]"));}catch(JSONException e){return new JSONArray();}}
  static void save(Context c,String k,JSONArray a){p(c).edit().putString(k,a.toString()).apply();}
  static void set(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException e){throw new RuntimeException(e);}}
  static JSONObject get(Context c,long id){JSONArray a=list(c,"items");for(int i=0;i<a.length();i++)if(a.optJSONObject(i).optLong("id")==id)return a.optJSONObject(i);return null;}
  static void put(Context c,JSONObject o){
    JSONArray a=list(c,"items"),b=new JSONArray();boolean found=false;
    for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x.optLong("id")==o.optLong("id")){b.put(o);found=true;}else b.put(x);}
    if(!found)b.put(o);save(c,"items",b);schedule(c,o);
  }
  static void delete(Context c,long id){
    JSONArray a=list(c,"items"),b=new JSONArray();
    for(int i=0;i<a.length();i++)if(a.optJSONObject(i).optLong("id")!=id)b.put(a.optJSONObject(i));
    save(c,"items",b);c.getSystemService(AlarmManager.class).cancel(pending(c,id));
  }
  static long next(JSONObject o,long from){
    int h=o.optInt("h"),m=o.optInt("m"),days=o.optInt("days"),rep=o.optInt("rep");
    boolean alarm=o.optBoolean("alarm");
    for(int i=0;i<(alarm?8:40000);i++){
      Calendar t=Calendar.getInstance();
      if(alarm){t.setTimeInMillis(from);t.add(Calendar.DATE,i);t.set(Calendar.HOUR_OF_DAY,h);t.set(Calendar.MINUTE,m);t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);}
      else{t.clear();t.set(o.optInt("y"),o.optInt("mo"),o.optInt("d"),h,m);
        if(rep==1)t.add(Calendar.DATE,i);if(rep==2)t.add(Calendar.DATE,7*i);if(rep==3)t.add(Calendar.MONTH,i);}
      boolean dayOk=!alarm||days==0||(days&(1<<(t.get(Calendar.DAY_OF_WEEK)-1)))!=0;
      if(t.getTimeInMillis()>from&&dayOk)return t.getTimeInMillis();
      if(!alarm&&rep==0)break;
    }
    return 0;
  }
  static PendingIntent pending(Context c,long id){
    Intent i=new Intent(c,AlarmReceiver.class).setData(Uri.parse("alarm://"+id));
    return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  }
  static void schedule(Context c,JSONObject o){
    AlarmManager am=c.getSystemService(AlarmManager.class);
    PendingIntent pi=pending(c,o.optLong("id"));am.cancel(pi);
    long n=o.optLong("next"),s=o.optLong("snooze"),t=s>0&&(n==0||s<n)?s:n;
    if(!o.optBoolean("on")||t==0)return;
    PendingIntent show=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
    try{am.setAlarmClock(new AlarmManager.AlarmClockInfo(t,show),pi);}
    catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,pi);}
  }
}
