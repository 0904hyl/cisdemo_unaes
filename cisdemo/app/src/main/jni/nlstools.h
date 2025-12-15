/*********************************************************
 Copyright (C),2013-2019,Electronic Technology Co.,Ltd.
 File name: 		nlstools.h
 Author: 			Txl
 Version: 			1.0
 Date: 				2016-11-8
 Description: 		
 History: 			
 					
   1.Date:	 		2016-11-8
 	 Author:	 	Txl
 	 Modification:  Created file
 	 
*********************************************************/
#ifndef _NLSTOOLS_H_
#define _NLSTOOLS_H_

#include <stdio.h>
#include <errno.h>
#include <signal.h>
#include <pthread.h>
#include <stdarg.h>
#include <fcntl.h>
#include <sys/types.h>
#include <dirent.h>
#include <time.h>
#include <string.h>
#include <android/log.h>

#ifdef __cplusplus
#if __cplusplus
extern "C" {
#endif
#endif

#define  LOG_TAG            "BSCisJni"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG,LOG_TAG,__VA_ARGS__)

#define SOCKET_SERVER_NAME "com.bs.cis.jnisocket"

#define NETTUILS_NAME "libbscisctl.so"
#define UNKNOW          "Unknow"

typedef int (*module_stream_proc)(int fmt, char* Buf, unsigned long BufLen);
typedef int (*module_nofity_proc)(int state, int param1, void* param2);

#define NAME_BSCIS_INIT 	"bscis_init"
#define NAME_BSCIS_DEINIT 	"bscis_deinit"
#define NAME_BSCIS_OPEN 	"bscis_open"
#define NAME_BSCIS_CLOSE 	"bscis_close"
#define NAME_BSCIS_START 	"bscis_start"
#define NAME_BSCIS_STOP 	"bscis_stop"
#define NAME_BSCIS_STATUS 	"bscis_status"
#define NAME_BSCIS_IOCTRL 	"bscis_ioctrl"
char dfbmppath[128]="/storage/emulated/0/dumpimg";
char g_BmpPath[128]={0};
char g_filepath[300] = {0};

typedef struct _BsCisLibHandle
{
	void* mHandle;
	void* (*m_cis_init)(int , int , int , int , int , module_stream_proc, module_nofity_proc);
	int (*m_cis_deinit)(void* );
	int (*m_cis_open)(void* );
	int (*m_cis_close)(void* );
	int (*m_cis_start)(void*);
	int (*m_cis_stop)(void* ,unsigned char *, unsigned long);
    int (*m_cis_status)(void* );
    int (*m_cis_ioctrl)(void* , int , int , void* );
}BsCisLibHandle;

#ifdef __cplusplus
#if __cplusplus
}
#endif
#endif

#endif /* ifndef _NLSTOOLS_H_ Edit By Txl 2016-11-8 */

