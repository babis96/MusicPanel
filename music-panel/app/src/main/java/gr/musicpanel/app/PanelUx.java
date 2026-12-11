package gr.musicpanel.app;

/** Pure local presentation policy: palette, column rule and contrast helpers. */
final class PanelUx {
 static final int LIGHT_BG=0xfffafafa,LIGHT_SURFACE=0xffeeeeee,LIGHT_TEXT=0xff171717,LIGHT_MUTED=0xff555555;
 static final int DARK_BG=0xff171717,DARK_SURFACE=0xff303030,DARK_TEXT=0xfff5f5f5,DARK_MUTED=0xffbdbdbd;
 static boolean columns(int width,float scale){return width>=320&&scale>0&&scale<=1.2f;}
 static double luminance(int color){
  double[] rgb={((color>>16)&255)/255.0,((color>>8)&255)/255.0,(color&255)/255.0};
  for(int i=0;i<3;i++)rgb[i]=rgb[i]<=.04045?rgb[i]/12.92:Math.pow((rgb[i]+.055)/1.055,2.4);
  return .2126*rgb[0]+.7152*rgb[1]+.0722*rgb[2];
 }
 static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
}
