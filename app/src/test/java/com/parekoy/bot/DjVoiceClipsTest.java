package com.parekoy.bot;

import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.Assert.*;

public class DjVoiceClipsTest {
 @Test public void topicsPreserveOrderAndMissingEntriesAreTolerated() throws Exception {
  String json="{\"station\":\"Parekoy Radio\",\"shared\":{\"stationIds\":[\"dj/shared/id01.enc\"],\"stingers\":[]},\"slots\":{\"mark\":{\"breaks\":[\"dj/mark/break01.enc\"],\"topics\":[{\"name\":\"topic 1\",\"parts\":[\"dj/mark/topic01-part01.enc\",\"dj/mark/topic01-part02.enc\"]}]}}}";
  Map<String,Object> m=DjVoiceClips.readManifest(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
  DjVoiceClips c=new DjVoiceClips(path -> { if(path.endsWith("part02.enc")) throw new java.io.IOException(); return new ByteArrayInputStream(new byte[]{1}); }, bytes -> new short[]{42},m);
  assertEquals(1,c.topicAssets("Mark").size());
  assertEquals(2,c.topicPartCount("mark",0));
  assertEquals("mark/topic01-part01.enc",c.topicPartAsset("mark",0,0));
  assertEquals("mark/topic01-part02.enc",c.topicPartAsset("mark",0,1));
  assertArrayEquals(new short[]{42},c.loadPath(c.topicPartAsset("mark",0,0)));
  assertNull(c.loadPath(c.topicPartAsset("mark",0,1)));
  assertEquals(1,c.sharedAssets("stationIds").size());
  assertEquals("shared/id01.enc",c.sharedAssets("stationIds").get(0));
 }
}
