package com.rrrtech.browser;

import android.content.Context;
import android.content.Intent;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.assertNotNull;

@RunWith(AndroidJUnit4.class)
public class NexusNoorShortcutTest {
    private final UiDevice device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    private UiObject2 waitFor(BySelector selector,String stage){
        UiObject2 node=device.wait(Until.findObject(selector),20000);
        assertNotNull(stage+"; foreground="+device.getCurrentPackageName(),node);
        return node;
    }

    @Test public void opensOfficialNoor360AndReturnsHome(){
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.startActivity(new Intent(context,Browser.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        waitFor(By.text("Nexus GX Pro"),"Nexus Home did not render");
        waitFor(By.desc("Noor360 Pro"),"Noor360 shortcut missing").click();
        waitFor(By.clazz("android.widget.EditText").text("https://noor360.pro/"),"Shortcut did not navigate to canonical HTTPS address");
        waitFor(By.desc("Home"),"Browser Home button missing").click();
        waitFor(By.text("Nexus GX Pro"),"Home did not return after Noor360 navigation");
    }
}
