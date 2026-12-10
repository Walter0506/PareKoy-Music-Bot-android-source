package com.parekoy.bot;
public class A2 { public static void main(String[] a){ String[][] t={{"Multo (Live at The Cozy Cove) - Cup of Joe","Nine Degrees North"},{"Na para bang by mariah deborah (lyrics)","x"},{"Tagpuan - Moira Dela Torre (Lyrics)","Lyrics PH"},{"Metallica: Enter Sandman (Official Music Video)","Metallica"}};
for(String[] x:t) System.out.println(x[0]+" -> "+SongKey.artist(x[0],x[1]));
System.out.println(SongKey.sameArtist("multo|cup of joe","misteryoso|cup of joe"));}}
