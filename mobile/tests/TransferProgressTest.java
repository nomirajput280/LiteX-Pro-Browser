package com.rrrtech.browser;

public final class TransferProgressTest {
    private static void expect(boolean result, String message) {
        if(!result)throw new AssertionError(message);
    }
    public static void main(String[] args) {
        expect(TransferProgress.percent(20,100)==20,"Show progress");
        expect(TransferProgress.percent(200,100)==100,"Clamp oversized transfers");
        expect(TransferProgress.percent(-1,100)==-1,"Unknown downloaded bytes");
        expect(TransferProgress.percent(20,-1)==-1,"Unknown total");
        expect(TransferProgress.percent(0,0)==-1,"No division by zero");
        expect(TransferProgress.percent(Long.MAX_VALUE,Long.MAX_VALUE)==100,"No overflow");
        expect(TransferProgress.bytes(-1).equals("Unknown size"),"Unknown bytes label");
        expect(TransferProgress.bytes(12).equals("12 B"),"Show byte units");
        String desktop=TransferProgress.desktopUserAgent("Mozilla/5.0 (Linux; Android 14; wv) Chrome/135.0.4920.50 Mobile Safari/537.36");
        expect(desktop.contains("Chrome/135.0.0.0")&&!desktop.contains("Android")&&!desktop.contains("Mobile"),"Use installed WebView major in desktop UA");
        expect(TransferProgress.desktopUserAgent("Unknown Engine").isEmpty(),"Reject unsupported version");
        System.out.println("10 download and desktop-view checks passed");
    }
}
