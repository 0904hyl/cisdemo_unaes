package com.bs.cisdemo;



import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bs.cis.CisImage;
import com.bs.erase.EraseActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class MainActivity extends AppCompatActivity {
    public static final String TAG = "BsCisImg";
    private Button mStart,mStop,mPower,mWB,mBB,mDelta,mWBT,mSet,toErase;
    private ImageView imageView;
    private CisImage mCisImage;
    private static final int CMD_UPDATE_IMAGE=10;

    public static void convertBmpToPng(String bmpFilePath, String pngFilePath) {
        // 1. 加载BMP图片
        Bitmap bitmap = BitmapFactory.decodeFile(bmpFilePath);
        if (bitmap == null) {
            System.out.println("无法加载BMP文件，请检查文件路径。");
            return;
        }

        // 2. 创建PNG文件
        File pngFile = new File(pngFilePath);
        FileOutputStream out = null;

        try {
            out = new FileOutputStream(pngFile);
            // 3. 将Bitmap写入PNG文件
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out);
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            // 4. 释放Bitmap资源
            if (!bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        mStart = findViewById(R.id.cisstart);
        mStart.setOnClickListener(onClickListener);

        mStop = findViewById(R.id.cisstop);
        mStop.setOnClickListener(onClickListener);
        mPower = findViewById(R.id.cispower);
        mPower.setOnClickListener(onClickListener);
        mWB = findViewById(R.id.ciswb);
        mBB = findViewById(R.id.cisbb);
        mDelta = findViewById(R.id.cisdelta);
        mWB.setOnClickListener(onClickListener);
        mBB.setOnClickListener(onClickListener);
        mDelta.setOnClickListener(onClickListener);
        mWBT = findViewById(R.id.ciswbt);
        mWBT.setOnClickListener(onClickListener);

        toErase = findViewById(R.id.to_es);
        toErase.setOnClickListener(onClickListener);
        mCisImage = CisImage.getInstance();
        mCisImage.setmScanImageCallback(new CisImage.CisImageCallback() {
            @Override
            public int onCisImageCallback(byte[] data, int Width, int Height, int type) {
                Log.d(TAG, "Width "+Width+" "+Height+" "+type);
                return 0;
            }
        });
        mCisImage.Init();
        imageView = findViewById(R.id.imgview);
        mPower.setText(mCisImage.getstatus()?"ON":"OFF");
        mSet = findViewById(R.id.cissetting);
        mSet.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(MainActivity.this, CisSetting.class);
                startActivity(intent);
            }
        });
    }

    class MyHandler extends Handler {
        @Override
        public void handleMessage(Message msg) {
            // Handle incoming messages
            switch (msg.what) {
                case CMD_UPDATE_IMAGE:
                    // Do something with the message
                    System.out.println("Received message: " + msg.obj);
                    String name = (String) msg.obj;
                    if(name !=null && !name.isEmpty()) {

                        File imgFile = new File(name); // 替换为您的图片路径
                        if (imgFile.exists()) {
                            Bitmap bitmap = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                            String bmppath = imgFile.getAbsolutePath();
                            String savepath = bmppath.replace(".bmp",".jpg");
                            Log.e(TAG, " src:"+bmppath+" dst:"+savepath);
                            imageView.setImageBitmap(bitmap);
                            convertBmpToPng(bmppath,savepath);

                            String srcbmppath = bmppath.replace("cis_bmp","cis_src");
                            String jpgsrcpath = savepath.replace("cis_bmp","cis_src");
                            convertBmpToPng(srcbmppath,jpgsrcpath);
                        }
                    }else{
                        Log.e(TAG, "onClick: cisstop null ");
                    }

                    break;
                default:
                    super.handleMessage(msg);
            }
        }
    }

    // Create an instance of MyHandler
    MyHandler myHandler = new MyHandler();

    View.OnClickListener onClickListener = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            if(view.getId() == R.id.cispower){
                Log.e(TAG, "onClick: cispower");
                if(mCisImage.getstatus())
                {
                    Log.e(TAG, "onClick: cispower close");
                    mCisImage.close();
                    mPower.setText("OFF");
                } else{
                    Log.e(TAG, "onClick: cispower open");
                    mCisImage.open();
                    mPower.setText("ON");
                }
            }else if(view.getId()==R.id.cisstart){
                Log.e(TAG, "onClick: cisstart");
                mCisImage.start();
            }else if(view.getId()==R.id.cisstop){
                Log.e(TAG, "onClick: cisstop");
                new Thread(() -> {
                    // Code to be executed in the new thread
                    String name = mCisImage.stop();
                    Log.e(TAG, "onClick: cisstop "+name);
                    Message msg=new Message();
                    msg.what = CMD_UPDATE_IMAGE;
                    msg.obj = name;
                    myHandler.sendMessage(msg);

                }).start();
            }else if(view.getId()==R.id.ciswb){
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        boolean ret = mCisImage.startWB();
                        if(ret){
                            mWB.setTextColor(Color.GREEN);
                        }else{
                            mWB.setTextColor(Color.RED);
                        }
                    }
                }).start();


            }else if(view.getId()==R.id.cisbb){
            new Thread(new Runnable() {
                @Override
                public void run() {
                boolean ret = mCisImage.startBlackBalance();
                    if(ret){
                        mBB.setTextColor(Color.GREEN);
                    }else{
                        mBB.setTextColor(Color.RED);
                    }
                }
            }).start();

            }else if(view.getId()==R.id.cisdelta){

                new Thread(new Runnable() {
                    @Override
                    public void run() {
                boolean ret = mCisImage.updateWBDelta();
                if(ret){
                    mDelta.setTextColor(Color.GREEN);
                }else{
                    mDelta.setTextColor(Color.RED);
                }
                    }
                }).start();
            }else if(view.getId()==R.id.ciswbt){
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                boolean ret = mCisImage.CisWBTest();
                if(ret){
                    mWBT.setTextColor(Color.GREEN);
                }else{
                    mWBT.setTextColor(Color.RED);
                }
                    }
                }).start();
            }else if(view.getId()==R.id.to_es){
                Intent intent = new Intent(MainActivity.this, EraseActivity.class);
                startActivity(intent);
            }

        }
    };
}