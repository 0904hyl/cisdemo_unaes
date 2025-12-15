/*********************************************************
 Copyright (C),2011-2017,NewLand Auto-ID Tech.,Ltd.
 File name: 		nls_scanner_jni.c
 Author: 			Tangxl
 Version: 			1.0
 Date: 				2014-6-23
 Description:
 History:

   1.Date:	 		2014-6-23
 	 Author:	 	Tangxl
 	 Modification:  Created file

*********************************************************/
#include <stdlib.h>
#include <stdio.h>
#include <pthread.h>
#include <semaphore.h>
#include <sys/time.h>
#include "jni.h"
#include "net.h"
#include "bmp.h"
#include "nlstools.h"
#include <string.h>
#include <android/native_window_jni.h>
#include "distribute.h"
#define _DLOPEN_SO_         1
#include "nlstools.h"

#define _JNI_SEND_IMAGE_    0
#define _JNI_UPGRADE_       1
#define _JNI_SHOW_IMAGE_    1
#define _JNI_SAVE_IMAGE_    1

#define DEFAULT_WIDTH   2592
#define DEFAULT_HEIGHT  1944

#define USE_CLASS_PATH  "com/bs/cis/CisImage"

JavaVM *g_jvm = NULL;
jobject g_obj = NULL;
jobject jContext = NULL;
jclass ccClass = NULL;

static unsigned char mInit = 0;
static BsCisLibHandle mBscisLibHandle;
static void * mCisdevicehandle=NULL;
#define LIBSO_PATH_SIZE     2

static const char* LIBSO_PATH[LIBSO_PATH_SIZE] =
{
   "./",
   "/system/lib64/",
};


static int SetJavaEnv(JNIEnv* env, jobject thiz)
{
    g_obj= (*env)->NewGlobalRef(env,thiz);
    (*env)->GetJavaVM(env,&g_jvm);
    return 0;
}

/*************************************************
 Function:		nlscan.scanner_decode_callback
 Descroption:	ɨ��ص�
 Input:
	1.event_code
	2.*arg
	3.*userdata
 Output:
 Return:
 Other:
*************************************************/
static int cam_preview_callback(void *userdata,int width, int height,int decodestate)
{

    JNIEnv *env;
    jclass cls;
    jmethodID cb_method;
    int ret = -1;
    int len = width*height;
    if (NULL == g_jvm || NULL == g_obj || NULL == userdata)
    {
        return -1;
    }

    if ((*g_jvm)->AttachCurrentThread(g_jvm,&env, NULL) != JNI_OK)
    {
        return -1;
    }

    do
    {
        cls = (*env)->GetObjectClass(env,g_obj);
        if (cls == NULL)
        {
            break;
        }

        cb_method = (*env)->GetStaticMethodID(env, cls,"PreViewCallBack","([BIII)V");
        if (cb_method == NULL)
        {
            break;
        }

        if (cb_method != NULL && len > 0)
        {
            jbyteArray msgbytes = (*env)->NewByteArray(env,len);
            (*env)->SetByteArrayRegion(env,msgbytes, 0, len, (const jbyte *)(userdata));
            (*env)->CallStaticVoidMethod(env,cls,cb_method,msgbytes, width, height,decodestate);
            (*env)->DeleteLocalRef(env,msgbytes);
        }

        ret = 0;
        if(cls)
        {
            (*env)->DeleteLocalRef(env,cls);
            cls = NULL;
        }
    }while(0);
    (*g_jvm)->DetachCurrentThread(g_jvm);
    return ret;
}



int module_nofity(int state, int param1, void* param2)
{
    return 0;
}

void checkfilepath(){
    if(access(dfbmppath,0)==-1)
    {
        if (mkdir(dfbmppath,0777))
        {
            LOGD("creat filepath name is %s \n",g_filepath);
        }
    }

}




static void SaveBmpOper(unsigned char* buf,int bufLen)
{

    char filepath[300];
    struct tm  *ptm;
    struct timeval now;
    long   ts;
    int    y,m,d,h,n,s,ms;
    ts = time(NULL);
    ptm = localtime(&ts);

    y = ptm->tm_year+1900;  //年
    m = ptm->tm_mon+1;      //月
    d = ptm->tm_mday;       //日
    h = ptm->tm_hour;       //时
    n = ptm->tm_min;        //分
    s = ptm->tm_sec;        //秒


    gettimeofday( &now, NULL );
    ms = now.tv_usec%1000;

    memset(g_filepath,0,sizeof(g_filepath));
    sprintf(g_filepath,"%s/%d%d%d%d%d%d%d.bmp",dfbmppath,y,m,d,h,n,s,ms);
    LOGD("SaveBmpOper name is %s ,codeLen is %d\n",g_filepath,bufLen);
    //scheckfilepath();
    WriteBmp(g_filepath, buf, 1080,1280);

}


int module_stream(int fmt, char* Buf, unsigned long BufLen)
{
    cam_preview_callback(Buf,1080,1280,fmt);
    return 0;
}

/*************************************************
 Function:		GetLibHandle
 Descroption:	 
 Input: 
	1.filename
 Output: 
 Return: 	
 Other:  
*************************************************/
static void* GetLibHandle(char* filename)
{
    void* handle = NULL;
    int i,Found = 0;
    char Path[500];
    char * buffer;

    for (i = 0 ; i < LIBSO_PATH_SIZE; i++) 
    {
        memset(Path,0,sizeof(filename));
        sprintf(Path, "%s%s",LIBSO_PATH[i],filename);
        LOGD(" Found Library [%s]",Path);
        handle = dlopen(Path, RTLD_LAZY);
        if(NULL != handle)
        {
            Found = 1;
            break;
        }
    }

    if(Found)
    {
        LOGD(" Found Library [%s]",Path);
    }

    return handle;
}



/*************************************************
 Function:		nls_InitNetPort
 Descroption:	 
 Input: 		None
 Output: 
 Return: 	
 Other:  
*************************************************/
static int Cis_InitNetPort(void)
{
	int ret = -1;
	if(mInit == 1)
	{
		return 0;
	}

    mBscisLibHandle.mHandle = GetLibHandle(NETTUILS_NAME);

    if(NULL == mBscisLibHandle.mHandle)
    {
    	return -1;
    }

    if(mBscisLibHandle.mHandle)
    {
        mBscisLibHandle.m_cis_init = (void *(*)(int, int, int, int,int, module_stream_proc, module_nofity_proc))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_INIT));
        mBscisLibHandle.m_cis_open = (int (*)(void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_OPEN));
        mBscisLibHandle.m_cis_close = (int (*)(void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_CLOSE));
        mBscisLibHandle.m_cis_start = (int (*)(void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_START));
        mBscisLibHandle.m_cis_stop = (int (*)(void *,unsigned char *,unsigned long))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_STOP));
        mBscisLibHandle.m_cis_status = (int (*)(void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_STATUS));
        mBscisLibHandle.m_cis_ioctrl = (int (*)(void *, int, int, void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_IOCTRL));
        mBscisLibHandle.m_cis_deinit = (int (*)(void *))(dlsym (mBscisLibHandle.mHandle, NAME_BSCIS_DEINIT));
    }
    else
    {
    }
    mCisdevicehandle = mBscisLibHandle.m_cis_init(1, 5 ,1, 1080 ,1280 , module_stream, module_nofity);
	return ret;
}



/*************************************************
 Function:		DeInit
 Descroption:	 
 Input: 		None
 Output: 
 Return: 	
 Other:  
*************************************************/
static int DeInit(void)
{
    int ret = 0;
    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        mBscisLibHandle.m_cis_deinit(mCisdevicehandle);
    }
    return ret;
}

/*************************************************
 Function:		InitNet
 Descroption:	����ɨ��
 Input:
	1.env
	2.thiz
	3.callbackFunc
	4.timeout
 Output:
 Return:
 Other:
*************************************************/
static jboolean InitNet(JNIEnv* env, jobject thiz,jint width, jint height,jint var3,jint var4)
{
    LOGD("InitNet 21");
    SetJavaEnv(env, thiz);
    int ret = Cis_InitNetPort();
	return false;
}

/*************************************************
 Function:		ScanOpen
 Descroption:
 Input: 		None
 Output:
 Return:
 Other:
*************************************************/
static int CisOpen(void)
{
    int ret = 0;
    if(mBscisLibHandle.mHandle != NULL){
        mBscisLibHandle.m_cis_open(mCisdevicehandle);
    }
    return ret;
}


/*************************************************
 Function:		ScanStart
 Descroption:
 Input: 		None
 Output:
 Return:
 Other:
*************************************************/
static int CisStart(void)
{
    int ret = 0;
    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        mBscisLibHandle.m_cis_start(mCisdevicehandle);
    }
    return ret;
}


/*************************************************
 Function:		subScanStop
 Descroption:
 Input: 		None
 Output:
 Return:
 Other:
*************************************************/
static jstring  CisStop(JNIEnv* env, jobject thiz)
{
    int ret = 0 ;
    unsigned char buffer[256]={0};
    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        ret = mBscisLibHandle.m_cis_stop(mCisdevicehandle,buffer,256);
        if(strlen(buffer)>0){
        return (*env)->NewStringUTF(env,buffer);;
        }
    }
    return NULL;
}


/*************************************************
 Function:		Scanclose
 Descroption:
 Input: 		None
 Output:
 Return:
 Other:
*************************************************/
static int Cisclose(void)
{
    int ret = 0;

    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        mBscisLibHandle.m_cis_close(mCisdevicehandle);
    }
    return ret;
}

/*************************************************
 Function:		Scanclose
 Descroption:
 Input: 		None
 Output:
 Return:
 Other:
*************************************************/
static int CisCommon(JNIEnv* env, jobject thiz,int Common,int cmd)
{
    int ret = 0;

    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        ret = mBscisLibHandle.m_cis_ioctrl(mCisdevicehandle,Common,cmd,NULL);
    }
    LOGD("CisCommon 1  %x",ret);

return ret;
}

static int CisStatus(void)
{
    int ret = 0;
    LOGD("CisStatus 1");

    if(mCisdevicehandle!=null && mBscisLibHandle.mHandle != NULL){
        LOGD("CisStatus 1");
        ret = mBscisLibHandle.m_cis_status(mCisdevicehandle);
    }
    return ret;
}


static const JNINativeMethod gMethods1[] = {
    { "JNI_Init",  			"(IIII)Z",               	(void *)InitNet },
    { "JNI_CisOpen",  			"()Z",               	                            (void *)CisOpen },
    { "JNI_CisStart",  			"()Z",               	                            (void *)CisStart },
    { "JNI_CisStop",  			"()Ljava/lang/String;",               	             (void *)CisStop },
    { "JNI_Cisclose",  			"()Z",               	                            (void *)Cisclose },
    { "JNI_CisStatus",  			"()I",               	                            (void *)CisStatus },
    { "JNI_DeInit",  			"()Z",               	                            (void *)DeInit },
    { "JNI_CisCommon",  			"(II)I",               	(void *)CisCommon},
};
	

/*************************************************
 Function:		register_methods
 Descroption:	ע��ɨ�貿��
 Input:
	1.env
 Output:
 Return:
 Other:
*************************************************/
static int register_methods(JNIEnv* env)
{
    static const char* const kClassName = USE_CLASS_PATH;
    jclass clazz;
    clazz = (*env)->FindClass(env,kClassName);
    if (clazz == NULL)
    {
        return -1;
    }

	if ((*env)->RegisterNatives(env,clazz, gMethods1,
            sizeof(gMethods1) / sizeof(gMethods1[0])) != JNI_OK)
    {
        return -1;
    }
    return 0;
}

/*************************************************
 Function:		JNI_OnLoad
 Descroption:	JNI Loader
 Input:
	1.vm
	2.reserved
 Output:
 Return:
 Other:
*************************************************/
jint JNI_OnLoad(JavaVM* vm, void* reserved)
{
    JNIEnv* env = NULL;
    jint result = -1;

    if ((*vm)->GetEnv(vm, (void**) &env, JNI_VERSION_1_4) != JNI_OK) {
        return -1;
    }
    
    if (register_methods(env) != 0)
    {
        goto fail;
    }
    result = JNI_VERSION_1_4;
    
    fail:
    return result;
}

