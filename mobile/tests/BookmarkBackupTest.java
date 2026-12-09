package com.rrrtech.browser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class BookmarkBackupTest {
    static void yes(boolean ok) { if (!ok) throw new AssertionError(); }
    static List<String> read(String text) throws IOException {
        return BookmarkBackup.decode(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }
    static void bad(String text) {
        try { read(text); throw new AssertionError("Accepted bad input"); }
        catch (IOException expected) {}
    }
    public static void main(String[] args) throws IOException {
        String one="https://example.com/article?q=1#part", two="https://noor360.pro/";
        byte[] backup=BookmarkBackup.encode(List.of(one, "http://bad", one, two, "https://u:p@example.com"));
        yes(BookmarkBackup.decode(new ByteArrayInputStream(backup)).equals(List.of(one, two)));
        yes(read("NEXUS-BOOKMARKS-1\r\n"+one+"\r\n").equals(List.of(one)));
        yes(read("NEXUS-BOOKMARKS-1\n").isEmpty());
        yes(!BookmarkBackup.allowed("https://example.com:70000/"));
        bad("other\n"+one+"\n");
        bad("NEXUS-BOOKMARKS-1\nhttps://user:secret@example.com/\n");
        bad("NEXUS-BOOKMARKS-1\nfile:///local\n");
        bad("NEXUS-BOOKMARKS-1\nhttps://example.com/\n\n"+two+"\n");
        bad("NEXUS-BOOKMARKS-1\nhttps://example.com/"+"a".repeat(2100));
        bad("NEXUS-BOOKMARKS-1\n"+"a".repeat(660000));
        bad("NEXUS-BOOKMARKS-1\n"+(one+"\n").repeat(301));
        yes(BookmarkBackup.merge(List.of(two),List.of(one,two)).equals(List.of(two,one)));
        List<String> full=new ArrayList<>();
        for(int i=0;i<BookmarkBackup.MAX_BOOKMARKS;i++)full.add("https://example.com/"+i);
        yes(BookmarkBackup.merge(full,List.of(one)).equals(full));
        System.out.println("13 bookmark backup checks passed.");
    }
}
