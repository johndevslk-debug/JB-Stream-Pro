package com.jb.narrator;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Type Tamil, hear it, save the audio. */
public class MainActivity extends Activity {
    private static final int SAVE=1;
    private static final String SARVAM="Sarvam voices", CLONE="My cloned voice (Sarvam)", AZURE="Sri Lankan Tamil (Azure)";
    private static final String[] LINES={"வணக்கம், எப்பிடி இருக்கிறியள்?","இண்டைக்கு என்ன செய்யப் போறியள்?","கொஞ்சம் பொறுங்கோ, நான் வாறன்.","சாப்பிட்டியளோ?"};
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private Spinner engine,voice;
    private EditText key,region,text;
    private TextView status;
    private Button speak,save,loadVoices;
    private MediaPlayer player;
    private File audio;
    private String extension="wav";
    private final List<Speech.Voice> cloned=new ArrayList<>();

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("narrator",MODE_PRIVATE);
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        int pad=dp(16);page.setPadding(pad,pad,pad,pad);
        ScrollView scroll=new ScrollView(this);scroll.addView(page);scroll.setFitsSystemWindows(true);setContentView(scroll);

        label(page,"Voice source");
        engine=spinner(page,new String[]{SARVAM,CLONE,AZURE});
        label(page,"API key (stays on this phone)");
        key=field(page,"Paste your key",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        region=field(page,"Azure region, e.g. southeastasia",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        label(page,"Voice");
        voice=spinner(page,new String[]{});
        loadVoices=button(page,"Load my cloned voices",this::fetchVoices);
        label(page,"Text");
        text=field(page,"தமிழில் எழுதுங்கோ",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setMinLines(4);text.setSaveEnabled(true);
        label(page,"Jaffna test lines (tap to add)");
        for(String line:LINES)button(page,line,()->text.append((text.length()==0?"":" ")+line));
        speak=button(page,"▶  Speak",this::generate);
        button(page,"Stop",this::stop);
        save=button(page,"Save audio",this::chooseFile);save.setEnabled(false);
        status=label(page,"");

        engine.setSelection(prefs.getInt("engine",0),false);
        showEngine();
        engine.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int position,long id){
                if(position!=prefs.getInt("engine",0)){store();prefs.edit().putInt("engine",position).apply();showEngine();}
            }
            public void onNothingSelected(AdapterView<?> p){}
        });
    }
    private String source(){return (String)engine.getSelectedItem();}
    private void showEngine(){
        String source=source();
        boolean azure=AZURE.equals(source),clone=CLONE.equals(source);
        key.setText(prefs.getString(azure?"azure_key":"sarvam_key",""));
        region.setText(prefs.getString("region",""));
        region.setVisibility(azure?View.VISIBLE:View.GONE);
        loadVoices.setVisibility(clone?View.VISIBLE:View.GONE);
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(clone?Speech.CLONE_LIMIT:azure?Speech.AZURE_LIMIT:Speech.SARVAM_LIMIT)});
        List<Speech.Voice> voices=new ArrayList<>();
        if(azure){voices.add(new Speech.Voice("ta-LK-SaranyaNeural","Saranya (female)"));voices.add(new Speech.Voice("ta-LK-KumarNeural","Kumar (male)"));}
        else if(clone)voices.addAll(cloned);
        else for(String name:new String[]{"shubh","ritu","priya","rahul","kavitha"})voices.add(new Speech.Voice(name,name));
        setVoices(voices);
    }
    private void setVoices(List<Speech.Voice> voices){
        ArrayAdapter<Speech.Voice> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,voices);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);voice.setAdapter(a);
    }
    /** Keys are saved under the source that was showing when they were typed. */
    private void store(){
        int shown=prefs.getInt("engine",0);
        prefs.edit().putString(shown==2?"azure_key":"sarvam_key",key.getText().toString().trim())
            .putString("region",region.getText().toString().trim()).apply();
    }
    private void fetchVoices(){
        String secret=key.getText().toString().trim();
        if(secret.isEmpty()){say("Enter your Sarvam key first.");return;}
        store();busy(true,"Loading your voices…");
        worker.execute(()->{try{
            List<Speech.Voice> found=Speech.voices(new String(Speech.call("https://api.sarvam.ai/voices",null,"api-subscription-key",secret),StandardCharsets.UTF_8));
            runOnUiThread(()->{cloned.clear();cloned.addAll(found);if(CLONE.equals(source()))setVoices(cloned);
                busy(false,found.isEmpty()?"No cloned voices yet. Make one in Sarvam Content Studio.":found.size()+" voice(s) loaded.");});
        }catch(Exception e){fail(e);}});
    }
    private void generate(){
        String words=text.getText().toString().trim(),secret=key.getText().toString().trim(),area=region.getText().toString().trim().toLowerCase(java.util.Locale.ROOT),source=source();
        Speech.Voice chosen=(Speech.Voice)voice.getSelectedItem();
        if(secret.isEmpty()){say("Enter your API key first.");return;}
        if(words.isEmpty()){say("Type something to speak.");return;}
        if(chosen==null){say("Load and choose a cloned voice first.");return;}
        if(AZURE.equals(source)&&!Speech.validRegion(area)){say("Enter your Azure region, for example southeastasia.");return;}
        store();stop();busy(true,"Making the audio…");
        worker.execute(()->{try{
            byte[] sound;String type="wav";
            if(AZURE.equals(source)){
                sound=Speech.call("https://"+area+".tts.speech.microsoft.com/cognitiveservices/v1",Speech.ssml(words,chosen.id),
                    "Ocp-Apim-Subscription-Key",secret,"Content-Type","application/ssml+xml","X-Microsoft-OutputFormat","audio-24khz-48kbitrate-mono-mp3","User-Agent","TamilNarrator");
                type="mp3";
            }else if(CLONE.equals(source)){
                String boundary="narrator"+System.nanoTime();
                byte[] reply=Speech.call("https://api.sarvam.ai/voices/clone",Speech.multipart(boundary,"voice_id",chosen.id,"text",words,"language_code","ta-IN"),
                    "api-subscription-key",secret,"Content-Type","multipart/form-data; boundary="+boundary);
                sound=Base64.decode(Speech.cloneAudio(new String(reply,StandardCharsets.UTF_8)),Base64.DEFAULT);
            }else{
                byte[] reply=Speech.call("https://api.sarvam.ai/text-to-speech",Speech.sarvamBody(words,chosen.id),
                    "api-subscription-key",secret,"Content-Type","application/json");
                sound=Base64.decode(Speech.sarvamAudio(new String(reply,StandardCharsets.UTF_8)),Base64.DEFAULT);
            }
            File file=new File(getCacheDir(),"narration."+type);
            try(FileOutputStream out=new FileOutputStream(file)){out.write(sound);}
            final String ready=type;
            runOnUiThread(()->{if(isDestroyed())return;audio=file;extension=ready;busy(false,"Ready.");play();});
        }catch(Exception e){fail(e);}});
    }
    private void play(){
        try{stop();player=new MediaPlayer();player.setDataSource(audio.getPath());player.prepare();player.start();}
        catch(Exception e){say("Could not play the audio.");}
    }
    private void stop(){if(player!=null){player.release();player=null;}}
    private void chooseFile(){
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("wav".equals(extension)?"audio/wav":"audio/mpeg").putExtra(Intent.EXTRA_TITLE,"narration."+extension),SAVE);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=SAVE||result!=RESULT_OK||data==null||audio==null)return;
        Uri target=data.getData();
        try(OutputStream out=getContentResolver().openOutputStream(target)){copy(audio,out);say("Saved.");}
        catch(Exception e){say("Could not save the file.");}
    }
    private static void copy(File from,OutputStream to)throws java.io.IOException{
        try(java.io.InputStream in=new java.io.FileInputStream(from)){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)to.write(b,0,n);}
    }
    private void fail(Exception e){
        String message=e instanceof java.net.UnknownHostException?"No internet, or the region is wrong."
            :e instanceof java.io.IOException&&e.getMessage()!=null?e.getMessage():"The service sent an unexpected reply.";
        runOnUiThread(()->{if(!isDestroyed())busy(false,message);});
    }
    private void busy(boolean on,String message){speak.setEnabled(!on);loadVoices.setEnabled(!on);engine.setEnabled(!on);save.setEnabled(!on&&audio!=null);say(message);}
    private void say(String message){status.setText(message);Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    @Override protected void onStop(){super.onStop();store();stop();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}

    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView label(LinearLayout p,String s){TextView v=new TextView(this);v.setText(s);v.setTextSize(14);v.setPadding(0,dp(10),0,dp(2));p.addView(v);return v;}
    private Button button(LinearLayout p,String s,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->run.run());p.addView(b);return b;}
    private EditText field(LinearLayout p,String hint,int type){EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);p.addView(e);return e;}
    private Spinner spinner(LinearLayout p,String[] items){
        Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);p.addView(s);return s;
    }
}
