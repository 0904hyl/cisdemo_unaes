package com.bs.cisdemo;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;

import androidx.annotation.IdRes;

import com.bs.cis.CisImage;

public class EditTexthelper {
    private EditText meditview;
    private Context mContext;
    private int getcmd,setcmd;
    private final static String TAG = "EditTexthelper";

    private TextWatcher mywatcher = new TextWatcher() {

        @Override
        public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            Log.e(TAG, "beforeTextChanged: ");
        }

        @Override
        public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            Log.e(TAG, "onTextChanged: ");
        }

        @Override
        public void afterTextChanged(Editable s) {
            if(!s.toString().isEmpty()){
                int setvalue = Integer.parseInt(s.toString(), 16);
                CisImage.getInstance().setCisPar(setcmd,setvalue&0xFF);
            }

            //Log.e(TAG, "afterTextChanged: "+s.toString()+" "+setvalue);

            // 文本变化之后的操作
        }
    };
    public EditTexthelper(Context context, EditText editview, int getcommon, int setcommon){
        mContext = context;
        meditview = editview;
        getcmd = getcommon;
        setcmd = setcommon;
        meditview.setText(Integer.toHexString(CisImage.getInstance().getCisPar(getcommon)));
        meditview.addTextChangedListener(mywatcher);
    }


}
