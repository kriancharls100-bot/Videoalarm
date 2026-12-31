package com.videoalarm;
import android.content.*; import org.json.*;

public class AlarmReceiver extends BroadcastReceiver {
  public void onReceive(Context c,Intent i){
    if(i.getData()!=null){
      c.startForegroundService(new Intent(c,RingService.class).putExtra("id",Long.parseLong(i.getData().getHost())));
      return;
    }
    JSONArray a=Store.list(c,"items");long now=System.currentTimeMillis();
    for(int k=0;k<a.length();k++){
      JSONObject o=a.optJSONObject(k);
      if(o.optBoolean("on")&&o.optLong("next")>now)Store.set(o,"next",Store.next(o,now));
      Store.put(c,o);
    }
  }
}
