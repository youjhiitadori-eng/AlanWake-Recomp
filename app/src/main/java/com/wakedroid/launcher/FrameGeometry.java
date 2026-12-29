package com.wakedroid.launcher;

/** Pure integer letterbox geometry shared by rendering and input. */
final class FrameGeometry {
    static final int MAX_DIMENSION = 4096;
    final int left, top, width, height;
    private final int sourceWidth, sourceHeight;
    private FrameGeometry(int left, int top, int width, int height, int sourceWidth, int sourceHeight) {
        this.left=left; this.top=top; this.width=width; this.height=height;
        this.sourceWidth=sourceWidth; this.sourceHeight=sourceHeight;
    }
    static FrameGeometry fit(int vw, int vh, int fw, int fh) {
        if (vw <= 0 || vh <= 0 || fw <= 0 || fh <= 0 ||
                fw > MAX_DIMENSION || fh > MAX_DIMENSION)
            throw new IllegalArgumentException("invalid geometry");
        double scale=Math.min((double)vw/fw,(double)vh/fh);
        int w=Math.min(vw,Math.max(1,(int)Math.round(fw*scale)));
        int h=Math.min(vh,Math.max(1,(int)Math.round(fh*scale)));
        return new FrameGeometry((vw-w)/2,(vh-h)/2,w,h,fw,fh);
    }
    int[] map(float x,float y,int fw,int fh) {
        if (fw != sourceWidth || fh != sourceHeight) return null;
        if (Float.isNaN(x)||Float.isNaN(y)||Float.isInfinite(x)||Float.isInfinite(y)||
                x<left||y<top||(double)x>=(long)left+width||(double)y>=(long)top+height) return null;
        return new int[]{Math.min(fw-1,(int)(((double)x-left)*fw/width)),
                         Math.min(fh-1,(int)(((double)y-top)*fh/height))};
    }
}
