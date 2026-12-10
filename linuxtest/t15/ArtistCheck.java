package com.parekoy.bot;
public class ArtistCheck { public static void main(String[] a){ String[][] t={
{"Ed Sheeran - Perfect (Official Music Video)","Ed Sheeran"},{"Shape of You","Ed Sheeran - Topic"},{"Perfect - Ed Sheeran (Lyrics)","7clouds"},
{"Ed Sheeran - Perfect (Lyrics)","7clouds"},{"Passenger | Let Her Go (Official Video)","Passenger"},{"Walang Iba - Ezra Band (Music Video)","Ezra Band"},
{"Eraserheads - Alapaap (Official Music Video)","Eraserheads Official Channel"},{"Ben&Ben - Kathang Isip | Official Music Video","Ben&Ben"},
{"Ed Sheeran x Justin Bieber - I Don't Care","EdSheeranVEVO"},{"Kathang Isip","Ben&Ben - Topic"},{"Moira Dela Torre - Tagpuan (Lyrics)","Lyrics PH"},
{"Bruno Mars - Just The Way You Are (Official Music Video)","Bruno Mars"},{"James Arthur - Say You Won't Let Go","James Arthur"}};
for(String[] x:t) System.out.println(x[0]+" | "+x[1]+" -> "+SongKey.artist(x[0],x[1]));
System.out.println(SongKey.sameArtist("ben and ben","benandben")+" "+SongKey.sameArtist("ed sheeran","sheeran")+" "+SongKey.sameArtist("ed","ed sheeran"));}}
