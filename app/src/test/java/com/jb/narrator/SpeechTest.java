package com.jb.narrator;
import org.junit.Test;
import static org.junit.Assert.*;
public class SpeechTest {
 @Test public void sarvamRequestAndReply()throws Exception{
  org.json.JSONObject body=new org.json.JSONObject(Speech.sarvamBody("வணக்கம்","shubh"));
  assertEquals("ta-IN",body.getString("target_language_code"));
  assertEquals("வணக்கம்",body.getString("text"));
  assertEquals("QUJD",Speech.sarvamAudio("{\"audios\":[\"QUJD\"]}"));
 }
 @Test public void clonedVoice()throws Exception{
  String form=Speech.multipart("b","voice_id","svc-1","text","சாப்பிட்டியளோ?");
  assertTrue(form.contains("name=\"voice_id\"\r\n\r\nsvc-1\r\n"));
  assertTrue(form.endsWith("--b--\r\n"));
  assertEquals("QUJD",Speech.cloneAudio("{\"audio\":\"QUJD\"}"));
  assertEquals("Amma",Speech.voices("{\"data\":{\"voices\":[{\"id\":\"svc-1\",\"name\":\"Amma\"}]}}").get(0).name);
 }
 @Test public void azureInputIsEscaped(){
  assertTrue(Speech.ssml("a<b&c","ta-LK-KumarNeural").contains("a&lt;b&amp;c"));
  assertTrue(Speech.validRegion("southeastasia"));
  assertFalse(Speech.validRegion("evil.example/x"));
 }
}
