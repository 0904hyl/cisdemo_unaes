/*********************************************************
 Copyright (C),2012-2018,Electronic Technology Co.,Ltd.
 File name: 		bmp.h
 Author: 			Txl
 Version: 			1.0
 Date: 				2015-9-21
 Description: 		
 History: 			
 					
   1.Date:	 		2015-9-21
 	 Author:	 	Txl
 	 Modification:  Created file
 	 
*********************************************************/
#ifndef _BMP_H_
#define _BMP_H_

#ifdef __cplusplus
#if __cplusplus
extern "C" {
#endif
#endif

typedef struct 
{
    unsigned short int type;
    unsigned int size;
    unsigned short int reserved1, reserved2;
    unsigned int offset;
} __attribute__ ((packed)) bmpfileheader_t;
	
	
typedef struct {
    unsigned int size;
    int width, height;
    unsigned short int planes;
    unsigned short int bits;
    unsigned int compression;
    unsigned int imagesize;
    int xresolution, yresolution;
    unsigned int ncolours;
    unsigned int importantcolours;
} __attribute__ ((packed)) bmpinfoheader_t;

typedef struct
{
    bmpfileheader_t filehead;
    bmpinfoheader_t infohead;
}bmp_file;

/*************************************************
 Function:		SaveFile
 Descroption:	b 
 Input: 
	1.filename
	2.char* buf
	3.len
 Output: 
 Return: 	
 Other:  
*************************************************/
void SaveFile(char* filename, unsigned char* buf, int len);

/*************************************************
 Function:		SaveBmp
 Descroption:	 
 Input: 
	1.filename
	2.char* buf
	3.width
	4.height
 Output: 
 Return: 	
 Other:  
*************************************************/
void WriteBmp(char* filename, unsigned char* buf, int width, int height);

/*************************************************
 Function:		ReadBmp
 Descroption:	 
 Input: 
	1.filename
	2.char* buf
	3.width
	4.height
 Output: 
 Return: 	
 Other:  
*************************************************/
void ReadBmp(char* filename, unsigned char* buf, int width, int height);


/*************************************************
 Function:		ReadBinFile
 Descroption:	 
 Input: 
	1.filename
	2.char** buf
	3.len
 Output: 
 Return: 	
 Other:  
*************************************************/
void ReadBinFile(char* filename, unsigned char** buf, int* len);

int CreatBmpHeader(unsigned char* buf,unsigned char* data ,int width, int height);


#ifdef __cplusplus
#if __cplusplus
}
#endif
#endif

#endif /* ifndef _BMP_H_ Edit By Txl 2015-9-21 */

