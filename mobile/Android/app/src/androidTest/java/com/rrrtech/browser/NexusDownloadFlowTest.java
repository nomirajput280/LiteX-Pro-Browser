package com.rrrtech.browser;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class NexusDownloadFlowTest {
    private static final String URL="https://github.com/nomirajput280/LiteX-Pro-Browser/releases/download/nexus-v0.1.0-beta.4/SHA256SUMS.txt";
    private static final String SHA="ee020f816b69e96041ca8d28ece832aa97575da4ee5f05e843af5a717d2d4046";
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private UiObject2 await(BySelector selector){
        UiObject2 node=device.wait(Until.findObject(selector),8000);
        assertNotNull("UI node missing: "+selector,node);
        return node;
    }
    private void choose(String text){
        await(By.text(Pattern.compile(Pattern.quote(text),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE))).click();
    }
    private void confirm(String expected){
        // Platform AlertDialog buttons are often rendered as REVIEW/SAVE.
        UiObject2 button=await(By.res("android","button1"));
        assertTrue("Unexpected positive action: "+button.getText(),expected.equalsIgnoreCase(button.getText()));
        button.click();
    }
    private void input(String value){
        UiObject2 edit=await(By.clazz("android.widget.EditText"));
        edit.setText(value);
        assertEquals("URL field contents",value,edit.getText());
    }

    @Test public void reviewsSourceOptionsAndSavesExactHttpsFile() throws Exception {
        Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
        c.startActivity(new Intent(c,Browser.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        await(By.desc("Downloads")).click();
        choose("Download tools");
        choose("Batch download");
        input(URL+"\nhttps://example.com/sample.mp4");
        confirm("Review");
        await(By.textContains("SHA256SUMS.txt"));
        await(By.textContains("sample.mp4"));
        choose("Cancel");
        choose("Download tools");
        choose("Choose source quality");
        input("Source original | "+URL);
        confirm("Review");
        choose("Source original · github.com");
        await(By.text("Save download?"));
        await(By.res("android","button3"));
        confirm("Save");

        DownloadManager dm=c.getSystemService(DownloadManager.class);
        assertNotNull(dm);
        long now=SystemClock.elapsedRealtime(),id=-1;
        for(long until=now+60000;SystemClock.elapsedRealtime()<until&&id<0;){
            try(Cursor rows=dm.query(new DownloadManager.Query())){
                if(rows!=null)while(rows.moveToNext()){
                    if(!URL.equals(rows.getString(rows.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))))continue;
                    int state=rows.getInt(rows.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    if(state==DownloadManager.STATUS_FAILED)
                        fail("Android DownloadManager failed: "+rows.getInt(rows.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)));
                    if(state==DownloadManager.STATUS_SUCCESSFUL){
                        id=rows.getLong(rows.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                        break;
                    }
                }
            }
            if(id<0)SystemClock.sleep(500);
        }
        assertTrue("HTTPS download did not finish",id>=0);
        Uri saved=dm.getUriForDownloadedFile(id);
        assertNotNull(saved);
        MessageDigest sha=MessageDigest.getInstance("SHA-256");
        try(InputStream in=c.getContentResolver().openInputStream(saved)){
            assertNotNull(in);
            byte[] data=new byte[512]; int n,bytes=0;
            while((n=in.read(data))!=-1){bytes+=n;assertTrue(bytes<=8192);sha.update(data,0,n);}
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:sha.digest())hex.append(String.format(Locale.ROOT,"%02x",b&0xff));
        assertEquals(SHA,hex.toString());
        choose("Refresh");
        await(By.text("Open file"));
        await(By.text("File options"));
        choose("Status: All");
        choose("Saved");
        await(By.text("Open file"));
        choose("Status: Saved");
        choose("Active");
        await(By.text("No downloads match this status."));
    }
}
