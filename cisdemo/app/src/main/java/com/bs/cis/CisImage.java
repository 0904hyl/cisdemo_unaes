package com.bs.cis;

import android.content.Context;
import android.util.Log;

public class CisImage {

    private static final String TAG = "CisImage";
    private static final int CIS_STATE_CLOSE = 0;
    private static final int CIS_STATE_OPEN = 1;
    private static final int CIS_STATE_START = 2;
    private static final int CIS_STATE_STOP = 3;
    private static final int CIS_COMMOND_SETWBT = 0x1000;
    private static final int CIS_COMMOND_SETWB = 0x1001;
    private static final int CIS_COMMOND_SETBB = 0x1002;
    private static final int CIS_COMMOND_SETWBD = 0x1003;

    public static final int CIS_SET_PATX =      0x2001;
    public static final int CIS_SET_PATY =      0x2002;
    public static final int CIS_SET_CISINIT =   0x2010;
    public static final int CIS_SET_CISMUX =    0x2011;
    public static final int CIS_SET_CISADC =    0x2012;
    public static final int CIS_SET_CISLBIREG = 0x2013;
    public static final int CIS_SET_CISRPGA =   0x2014;
    public static final int CIS_SET_CISGPGA =   0x2015;
    public static final int CIS_SET_CISBPGA =   0x2016;
    public static final int CIS_SET_CISRDAC =   0x2017;
    public static final int CIS_SET_CISRMSB =   0x2018;
    public static final int CIS_SET_CISGDAC =   0x2019;
    public static final int CIS_SET_CISGMSB =   0x201A;
    public static final int CIS_SET_CISBDAC =   0x201B;
    public static final int CIS_SET_CISBMSB =   0x201C;
    public static final int CIS_SET_CISISELR =  0x201D;
    public static final int CIS_SET_CISISELG =  0x201E;
    public static final int CIS_SET_CISISELB =  0x201F;
    public static final int CIS_SET_CISRESE1 =  0x2020;
    public static final int CIS_SET_CISRESE2 =  0x2021;

    public static final int CIS_GET_PATX =      0x2101;
    public static final int CIS_GET_PATY =      0x2102;
    public static final int CIS_GET_CISINIT =   0x2110;
    public static final int CIS_GET_CISMUX =    0x2111;
    public static final int CIS_GET_CISADC =    0x2112;
    public static final int CIS_GET_CISLBIREG = 0x2113;
    public static final int CIS_GET_CISRPGA =   0x2114;
    public static final int CIS_GET_CISGPGA =   0x2115;
    public static final int CIS_GET_CISBPGA =   0x2116;
    public static final int CIS_GET_CISRDAC =   0x2117;
    public static final int CIS_GET_CISRMSB =   0x2118;
    public static final int CIS_GET_CISGDAC =   0x2119;
    public static final int CIS_GET_CISGMSB =   0x211A;
    public static final int CIS_GET_CISBDAC =   0x211B;
    public static final int CIS_GET_CISBMSB =   0x211C;
    public static final int CIS_GET_CISISELR =  0x211D;
    public static final int CIS_GET_CISISELG =  0x211E;
    public static final int CIS_GET_CISISELB =  0x211F;
    public static final int CIS_GET_CISRESE1 =  0x2120;
    public static final int CIS_GET_CISRESE2 =  0x2121;


    private static CisImage mInstance = new CisImage();

    private static CisImageCallback mCisImageCallback = null;

    public  void setmScanImageCallback(CisImageCallback Callback) {
        mCisImageCallback = Callback;
    }

    private CisImage() {
        Log.d(TAG, "new SoftEngine()");
    }

    public static CisImage getInstance(Context context) {
        return mInstance;
    }

    public static CisImage getInstance() {
        return mInstance;
    }

    static {
        loadLibraries();
    }


    public boolean Init(){
        Log.d(TAG, "[Init] ");
        JNI_Init(1,2,3,4);
        return false;
    }


    public boolean DeInit(){
        return JNI_DeInit();
    }
    public boolean open(){
        return JNI_CisOpen();
    }

    public boolean close(){
        return JNI_Cisclose();
    }
    public boolean start(){
        return JNI_CisStart();
    }
    public String stop(){
        return JNI_CisStop();
    }
    public boolean getstatus(){
        return JNI_CisStatus()!=0;
    }

    public boolean startWB(){
        int val = JNI_CisCommon(CIS_COMMOND_SETWB,0);
        return  val == 1;
    }
    public boolean startBlackBalance(){
        int val = JNI_CisCommon(CIS_COMMOND_SETBB,0);
        return  val == 1;
    }
    public boolean updateWBDelta(){
        int val = JNI_CisCommon(CIS_COMMOND_SETWBD,0);
        return  val == 1;
    }

    public int getCisPar(int commond){
        if(commond >= CIS_GET_PATX && commond <= CIS_GET_CISRESE2)
            return JNI_CisCommon(commond,0);
        else
            return -1;
    }

    public boolean setCisPar(int commond,int value){
        if(commond >= CIS_SET_PATX && commond <= CIS_SET_CISRESE2)
            return JNI_CisCommon(commond,value)==value;
        else
            return false;
    }

    public boolean CisWBTest(){
        int val = JNI_CisCommon(CIS_COMMOND_SETWBT,0);
        return  val == 1;
    }
    public static void PreViewCallBack(byte[] Data, int Width, int Height, int type){
        Log.d(TAG, "[PreViewCallBack] "+Data.length+"Width:"+Width+" Height:"+Height+" type:"+type);
        if(mCisImageCallback !=null){
            mCisImageCallback.onCisImageCallback(Data,Width,Height,type);
        }
    }

    public static void loadLibraries()
    {
        System.loadLibrary("bscisjni");
    }

    public native boolean JNI_Init(int var1, int var2, int var3, int var4);
    public native boolean JNI_CisOpen();
    public native boolean JNI_CisStart();
    public native String JNI_CisStop();
    public native boolean JNI_Cisclose();
    public native int JNI_CisStatus();
    public native int JNI_CisCommon(int common,int cmd);
    public native boolean JNI_DeInit();

    public interface CisImageCallback {
        /**
         * 扫码结果回调函数
         *
         * @param Width  回调yuv图像宽
         *
         * @param Height  回调yuv图像高
         * @param data    图像数据 Code data.
         * @param type    类型默认5
         */
        int onCisImageCallback(byte[] data, int Width, int Height, int type);
    }

}
