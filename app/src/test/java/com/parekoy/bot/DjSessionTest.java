package com.parekoy.bot;
import org.junit.Test;
import static org.junit.Assert.*;
public class DjSessionTest {
 @Test public void slotsCoverFullLocalDayAndChangeGeneration() {
  for(int h=0;h<24;h++){ DjSchedule.Slot s=DjSchedule.forHour(h); assertEquals((h/3)*3,s.startHour); }
  DjSession d=new DjSession(); long g=d.start(23); assertEquals(21,d.slot().startHour);
  assertTrue(d.changeSlot(0)); assertEquals(0,d.slot().startHour);
  long ng=d.switchSlot(3); assertTrue(ng>g); assertEquals(3,d.slot().startHour);
 }
 @Test public void topicChoiceIsStableAndPartsAdvanceInOrder() {
  DjSession d=new DjSession(); d.start(6); int topic=d.pickTopic(8);
  assertTrue(topic>=0&&topic<8); assertEquals(topic,d.pickTopic(8)); d.selectTopic(topic);
  assertEquals(0,d.nextTopicPart()); assertEquals(1,d.nextTopicPart()); assertEquals(2,d.topicPartsPlayed());
 }
 @Test public void searchMayArriveBeforeOrAfterIntroAndOnlyStagesFirstTrackUntilIntroCompletes() {
  DjSession d=new DjSession(); d.start(6);
  Track first=Track.request("https://www.youtube.com/watch?v=abcdefghijk","DJ Mark");
  d.markIntro();
  d.stageFirstTrack(first); // candidate search completed before cue callback
  assertNull(d.takeFirstTrackIfReady());
  d.introPlaybackComplete();
  assertSame(first,d.takeFirstTrackIfReady());
  assertNull(d.takeFirstTrackIfReady());
  DjSession r=new DjSession(); r.start(6); r.markIntro(); r.introPlaybackComplete();
  Track late=Track.request("https://www.youtube.com/watch?v=lmnopqrstuv","DJ Mark");
  r.stageFirstTrack(late); // cue callback completed before search
  assertSame(late,r.takeFirstTrackIfReady());
 }
 @Test public void breakCadenceCountsCompletedTracksOnly() {
  DjSession d=new DjSession(); d.start(6); assertFalse(d.shouldBreak());
  for(int i=0;i<4;i++){d.completedSong();assertFalse(d.shouldBreak());}
  d.completedSong();assertTrue(d.shouldBreak());
 }
}
