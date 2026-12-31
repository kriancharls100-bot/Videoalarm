package com.videoalarm;
import android.app.*; import android.content.*; import android.net.Uri; import android.os.*; import android.widget.*; import android.view.View;
import android.provider.Settings; import android.provider.OpenableColumns; import android.database.Cursor;
import org.json.*; import java.util.*;

public class MainActivity extends Activity {
  static final String[] DAYS={"Sun","Mon","Tue","Wed","Thu","Fri","Sat"},REP={"Once","Daily","Weekly","Monthly"};
  int screen;
  static LinearLayout column(Context c){LinearLayout v=new LinearLayout(c);v.setOrientation(1);v.setPadding(40,40,40,40);v.setFitsSystemWindows(true);return v;}
  static TextView text(Context c,LinearLayout v,String s,int size){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setPadding(0,16,0,16);v.addView(t);return t;}
  static Button button(Context c,LinearLayout v,String s,Runnable r){Button b=new Button(c);b.setText(s);b.setOnClickListener(x->r.run());v.addView(b);return b;}
  void page(View v){ScrollView s=new ScrollView(this);s.setFillViewport(true);s.addView(v);setContentView(s);}
  protected void onCreate(Bundle b){
    super.onCreate(b);LinearLayout v=column(this);v.setGravity(17);
    ImageView icon=new ImageView(this);icon.setImageResource(R.mipmap.ic_launcher);v.addView(icon,300,300);
    text(this,v,"Video Alarm",34);text(this,v,"Wake up to your own videos.",18);
    button(this,v,"Get started",()->{if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);home();});
    page(v);
  }
  protected void onResume(){super.onResume();if(screen==1)home();}
  public void onBackPressed(){if(screen==2)home();else super.onBackPressed();}
  void home(){
    screen=1;LinearLayout v=column(this);
    if(!Settings.canDrawOverlays(this))button(this,v,"Allow popup over other apps",()->ask(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
    if(Build.VERSION.SDK_INT>=34&&!getSystemService(NotificationManager.class).canUseFullScreenIntent())button(this,v,"Allow full-screen alarm",()->ask(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT));
    button(this,v,"Add alarm",()->edit(null,true));button(this,v,"Add reminder",()->edit(null,false));
    JSONArray a=Store.list(this,"items");
    for(int i=0;i<a.length();i++){
      JSONObject o=a.optJSONObject(i);boolean alarm=o.optBoolean("alarm");long id=o.optLong("id");
      String days="";for(int d=0;d<7;d++)if((o.optInt("days")&(1<<d))!=0)days+=DAYS[d]+" ";
      String when=alarm?(days.isEmpty()?"Once":days):REP[o.optInt("rep")]+" from "+o.optInt("d")+"/"+(o.optInt("mo")+1)+"/"+o.optInt("y");
      Switch sw=new Switch(this);sw.setTextSize(20);sw.setPadding(0,40,0,8);sw.setText(String.format("%02d:%02d  %s\n%s",o.optInt("h"),o.optInt("m"),o.optString("name"),when));
      sw.setChecked(o.optBoolean("on"));v.addView(sw);
      sw.setOnCheckedChangeListener((x,on)->{long n=on?Store.next(o,System.currentTimeMillis()):0;if(on&&n==0)Toast.makeText(this,"That time has passed. Edit the date.",1).show();Store.set(o,"on",n>0);Store.set(o,"next",n);Store.set(o,"snooze",0);Store.put(this,o);home();});
      LinearLayout row=new LinearLayout(this);v.addView(row);
      button(this,row,"Edit",()->edit(o,alarm));button(this,row,"Test",()->startForegroundService(new Intent(this,RingService.class).putExtra("id",id)));
      button(this,row,"Delete",()->new AlertDialog.Builder(this).setMessage("Delete this?").setPositiveButton("Delete",(d,w)->{Store.delete(this,id);home();}).setNegativeButton("Keep",null).show());
    }
    text(this,v,"My videos",22);
    button(this,v,"Add videos",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),2));
    JSONArray vids=Store.list(this,"videos");
    for(int i=0;i<vids.length();i++){int k=i;button(this,v,"Remove "+vids.optJSONObject(i).optString("name"),()->{vids.remove(k);Store.save(this,"videos",vids);home();});}
    page(v);
  }
  void ask(String action){startActivity(new Intent(action,Uri.parse("package:"+getPackageName())));}
  protected void onActivityResult(int req,int res,Intent data){
    super.onActivityResult(req,res,data);if(req!=2||res!=RESULT_OK||data==null)return;
    List<Uri> uris=new ArrayList<>();
    if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());
    JSONArray vids=Store.list(this,"videos");
    for(Uri u:uris){
      try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException e){continue;}
      String name="Video";try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}
      JSONObject o=new JSONObject();Store.set(o,"uri",u.toString());Store.set(o,"name",name);vids.put(o);
    }
    Store.save(this,"videos",vids);home();
  }
  Spinner spin(LinearLayout v,List<String> options,int selected){
    Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,options));s.setSelection(Math.max(0,selected));v.addView(s,-1,140);return s;
  }
  void edit(JSONObject old,boolean alarm){
    screen=2;LinearLayout v=column(this);Calendar now=Calendar.getInstance();JSONObject o=old!=null?old:new JSONObject();
    int[] t={o.optInt("h",now.get(11)),o.optInt("m",now.get(12)),o.optInt("y",now.get(1)),o.optInt("mo",now.get(2)),o.optInt("d",now.get(5)),o.optInt("days")};
    Button time=button(this,v,"",()->{});Runnable showTime=()->time.setText(String.format("Time %02d:%02d",t[0],t[1]));showTime.run();
    time.setOnClickListener(x->new TimePickerDialog(this,(p,h,m)->{t[0]=h;t[1]=m;showTime.run();},t[0],t[1],true).show());
    EditText name=new EditText(this);name.setHint("Name");name.setText(o.optString("name"));v.addView(name);
    Spinner rep=null;
    if(alarm)button(this,v,"Repeat days",()->{boolean[] on=new boolean[7];for(int d=0;d<7;d++)on[d]=(t[5]&(1<<d))!=0;new AlertDialog.Builder(this).setMultiChoiceItems(DAYS,on,(d,i,c)->t[5]=c?t[5]|(1<<i):t[5]&~(1<<i)).setPositiveButton("Done",null).show();});
    else{
      Button date=button(this,v,"",()->{});Runnable showDate=()->date.setText("Date "+t[4]+"/"+(t[3]+1)+"/"+t[2]);showDate.run();
      date.setOnClickListener(x->new DatePickerDialog(this,(p,y,mo,d)->{t[2]=y;t[3]=mo;t[4]=d;showDate.run();},t[2],t[3],t[4]).show());
      rep=spin(v,Arrays.asList(REP),o.optInt("rep"));
    }
    Spinner sound=spin(v,Arrays.asList("Alarm sound","Notification sound","Ringtone","Vibrate only"),o.optInt("sound"));
    List<String> names=new ArrayList<>(Arrays.asList("No video","Random video")),uris=new ArrayList<>(Arrays.asList("","random"));JSONArray vids=Store.list(this,"videos");
    for(int i=0;i<vids.length();i++){names.add(vids.optJSONObject(i).optString("name"));uris.add(vids.optJSONObject(i).optString("uri"));}
    Spinner video=spin(v,names,uris.indexOf(o.optString("video")));Spinner repeat=rep;
    button(this,v,"Save",()->{
      JSONObject x=new JSONObject();String[] keys={"h","m","y","mo","d","days"};for(int i=0;i<6;i++)Store.set(x,keys[i],t[i]);
      Store.set(x,"id",old!=null?old.optLong("id"):System.currentTimeMillis());Store.set(x,"alarm",alarm);
      Store.set(x,"name",name.getText().toString().trim());Store.set(x,"rep",repeat==null?0:repeat.getSelectedItemPosition());
      Store.set(x,"sound",sound.getSelectedItemPosition());Store.set(x,"video",uris.get(video.getSelectedItemPosition()));
      long n=Store.next(x,System.currentTimeMillis());if(n==0){Toast.makeText(this,"Pick a future date and time",1).show();return;}
      Store.set(x,"next",n);Store.set(x,"on",true);Store.put(this,x);home();
    });
    button(this,v,"Cancel",this::home);page(v);
  }
}
