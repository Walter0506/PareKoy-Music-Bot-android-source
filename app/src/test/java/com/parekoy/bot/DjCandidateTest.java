package com.parekoy.bot;
import org.junit.Test;
import static org.junit.Assert.*;

public class DjCandidateTest {
 @Test public void eachSlotSearchHasAtLeastOneRepresentativeCandidateAndRejectsWrongGenre() {
  for(DjSchedule.Slot s:DjSchedule.slots()) {
   String title,channel;
   if(s.startHour==0){title="Soft acoustic ballad";channel="Acoustic OPM";}
   else if(s.genre.contains("gospel")){title="Gospel worship praise";channel="Christian music";}
   else if(s.genre.contains("dance")){title="EDM dance hits";channel="Dance club";}
   else if(s.genre.contains("hip-hop")){title="Hip hop rap";channel="Rap";}
   else if(s.genre.contains("mellow")){title="Mellow acoustic easy listening";channel="OPM";}
   else if(s.genre.contains("reggae")){title="Reggae budots remix";channel="Reggae";}
   else if(s.genre.contains("driving")){title="Upbeat road trip songs";channel="Driving music";}
   else {title="Chill acoustic lofi";channel="Chill";}
   assertTrue(s.name+" representative did not match",DjSchedule.matchesGenre(s,title,channel));
  }
  assertFalse(DjSchedule.matchesGenre(DjSchedule.forHour(6),"Classical piano","Piano channel"));
  assertFalse("no relaxed fallback for dance slot", DjSchedule.matchesGenre(DjSchedule.forHour(6),"Classical piano","Piano channel"));
  assertFalse("gospel must reject reggae", DjSchedule.matchesGenre(DjSchedule.forHour(3),"Reggae hit","Reggae band"));
  assertFalse("Jethro must reject gospel", DjSchedule.matchesGenre(DjSchedule.forHour(21),"Gospel praise","Worship band"));
  assertFalse(DjSchedule.candidateAllowed(DjSchedule.forHour(6),new YouTube.MixEntry("abcdef12345","Classical piano",220,"Piano channel")));
 }
 @Test public void longFormAndLowQualityCandidatesAreExcludedForEveryDjIncludingJethro() {
  for(DjSchedule.Slot slot:DjSchedule.slots()) {
   assertTrue(slot.name, DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("abcdefghijk", "Official Audio", 300, representativeChannel(slot))));
   assertFalse(slot.name+" accepts overlong track", DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("lmnopqrstuv", "Official Audio", 421, representativeChannel(slot))));
   assertFalse(slot.name+" accepts a mix", DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("zyxwvutsrqp", "Nonstop Mix", 300, representativeChannel(slot))));
   assertFalse(slot.name+" accepts compilation", DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("0123456789A", "Full album compilation", 300, representativeChannel(slot))));
   assertFalse(slot.name+" accepts music video", DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("12345678901", "Official Music Video", 300, representativeChannel(slot))));
   assertFalse(slot.name+" accepts explicit upload", DjSchedule.candidateAllowed(slot, new YouTube.MixEntry("12345678902", "Official Audio Explicit", 300, representativeChannel(slot))));
  }
 }

 @Test public void remixTitlesStillPlayButLongFormMixesAndKaraokeDoNot() {
  DjSchedule.Slot troy=DjSchedule.forHour(15);
  assertTrue("a budots remix is the slot's own music", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("abcdefghijk","Budots Remix 2024 Official Audio",240,"Reggae Budots")));
  assertTrue("a reggae remix is the slot's own music", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("lmnopqrstuv","Reggae Remix - Official Audio",200,"Reggae Mix Channel")));
  assertFalse("an hour-long mix is still long form", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("zyxwvutsrqp","Reggae Budots Mix 2024",300,"Reggae Budots")));
  assertFalse("nonstop is still long form", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("0123456789A","Budots Nonstop Remix",300,"Reggae Budots")));
  assertFalse("karaoke is never the show", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("12345678902","Budots Remix Karaoke",240,"Reggae Budots")));
  assertFalse("minus one is karaoke", DjSchedule.candidateAllowed(troy, new YouTube.MixEntry("12345678903","Reggae Budots Minus One",240,"Reggae Budots")));
  for(DjSchedule.Slot s:DjSchedule.slots())
   assertTrue(s.name, DjSchedule.candidateAllowed(s, new YouTube.MixEntry("abcdefghijk","Official Audio Remix",300,representativeChannel(s))));
 }

 private static String representativeChannel(DjSchedule.Slot s) {
  if(s.startHour==0) return "Acoustic OPM";
  if(s.genre.contains("gospel")) return "Christian gospel worship";
  if(s.genre.contains("dance")) return "EDM dance club";
  if(s.genre.contains("hip-hop")) return "Hip hop rap";
  if(s.genre.contains("mellow")) return "Mellow acoustic";
  if(s.genre.contains("reggae")) return "Reggae budots";
  if(s.genre.contains("driving")) return "Upbeat road trip";
  return "Chill acoustic lofi";
 }

}
