package com.parekoy.bot;
import org.junit.Test;
import static org.junit.Assert.*;
public class GeminiMuteModeTest {
 @Test public void mutedVoiceDoesNotDuckOrSpeakButCanResume() {
  GeminiVoice v=new GeminiVoice(); v.setOn(true); short[] pcm=new short[2400]; java.util.Arrays.fill(pcm,(short)1000); v.add(pcm);
  float[] l=new float[2400],r=new float[2400]; v.mix(l,r,l.length,true); assertTrue(v.speaking());
  v.setMuted(true); java.util.Arrays.fill(l,1f);java.util.Arrays.fill(r,1f);v.mix(l,r,l.length,true);
  assertFalse(v.speaking()); assertFalse(v.isOn()); assertTrue(l[2399] > 0f);
  v.setMuted(false); assertTrue(v.isOn());
 }
}
