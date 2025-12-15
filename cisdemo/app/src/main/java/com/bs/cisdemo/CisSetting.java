package com.bs.cisdemo;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bs.cis.CisImage;

import java.util.ArrayList;

public class CisSetting extends AppCompatActivity {
    private EditText patx,paty,cisInit,cisMux,cisADC,cisLblReg,cisRpga,cisGpga,cisBpga,cisRDac,cisRMsb,cisGDac,cisGMsb,cisBDac,cisBMsb,cisIselr,cisIselg,cisIselb,cisRese1,cisRese2;
    private ArrayList<EditTexthelper> list = new ArrayList<EditTexthelper>();
    private final static String TAG = "CisSetting";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_cis_setting);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        initview();
    }


    private void initview(){
        patx = findViewById(R.id.patx);
        list.add(new EditTexthelper(this,patx,CisImage.CIS_GET_PATX,CisImage.CIS_SET_PATX));
        paty = findViewById(R.id.paty);
        list.add(new EditTexthelper(this,paty,CisImage.CIS_GET_PATY,CisImage.CIS_SET_PATY));
        cisInit = findViewById(R.id.cisInit);
        list.add(new EditTexthelper(this,cisInit,CisImage.CIS_GET_CISINIT,CisImage.CIS_SET_CISINIT));
        cisMux = findViewById(R.id.cisMux);
        list.add(new EditTexthelper(this,cisMux,CisImage.CIS_GET_CISMUX,CisImage.CIS_SET_CISMUX));
        cisADC = findViewById(R.id.cisADC);
        list.add(new EditTexthelper(this,cisADC,CisImage.CIS_GET_CISADC,CisImage.CIS_SET_CISADC));
        cisLblReg = findViewById(R.id.cisLblReg);
        list.add(new EditTexthelper(this,cisLblReg,CisImage.CIS_GET_CISLBIREG,CisImage.CIS_SET_CISLBIREG));
        cisRpga = findViewById(R.id.cisRpga);
        list.add(new EditTexthelper(this,cisRpga,CisImage.CIS_GET_CISRPGA,CisImage.CIS_SET_CISRPGA));
        cisGpga = findViewById(R.id.cisGpga);
        list.add(new EditTexthelper(this,cisGpga,CisImage.CIS_GET_CISGPGA,CisImage.CIS_SET_CISGPGA));
        cisBpga = findViewById(R.id.cisBpga);
        list.add(new EditTexthelper(this,cisBpga,CisImage.CIS_GET_CISBPGA,CisImage.CIS_SET_CISBPGA));

//cisRDac,cisRMsb,cisGDac,cisGMsb,cisBDac,cisBMsb,cisIselr,cisIselg,cisIselb,cisRese1,cisRese2;
        cisRDac = findViewById(R.id.cisRDac);
        list.add(new EditTexthelper(this,cisRDac,CisImage.CIS_GET_CISRDAC,CisImage.CIS_SET_CISRDAC));
        cisRMsb = findViewById(R.id.cisRMsb);
        list.add(new EditTexthelper(this,cisRMsb,CisImage.CIS_GET_CISRMSB,CisImage.CIS_SET_CISRMSB));
        cisGDac = findViewById(R.id.cisGDac);
        list.add(new EditTexthelper(this,cisGDac,CisImage.CIS_GET_CISGDAC,CisImage.CIS_SET_CISGDAC));
        cisGMsb = findViewById(R.id.cisGMsb);
        list.add(new EditTexthelper(this,cisGMsb,CisImage.CIS_GET_CISRMSB,CisImage.CIS_SET_CISRMSB));
        cisBDac = findViewById(R.id.cisBDac);
        list.add(new EditTexthelper(this,cisBDac,CisImage.CIS_GET_CISBDAC,CisImage.CIS_SET_CISBDAC));
        cisBMsb = findViewById(R.id.cisBMsb);
        list.add(new EditTexthelper(this,cisBMsb,CisImage.CIS_GET_CISBMSB,CisImage.CIS_SET_CISBMSB));

        cisIselr = findViewById(R.id.cisIselr);
        list.add(new EditTexthelper(this,cisIselr,CisImage.CIS_GET_CISISELR,CisImage.CIS_SET_CISISELR));
        cisIselg = findViewById(R.id.cisIselg);
        list.add(new EditTexthelper(this,cisIselg,CisImage.CIS_GET_CISISELG,CisImage.CIS_SET_CISISELG));
        cisIselb = findViewById(R.id.cisIselb);
        list.add(new EditTexthelper(this,cisIselb,CisImage.CIS_GET_CISISELB,CisImage.CIS_SET_CISISELB));

        cisRese1 = findViewById(R.id.cisRese1);
        list.add(new EditTexthelper(this,cisRese1,CisImage.CIS_GET_CISRESE1,CisImage.CIS_SET_CISRESE1));
        cisRese2 = findViewById(R.id.cisRese2);
        list.add(new EditTexthelper(this,cisRese2,CisImage.CIS_GET_CISRESE2,CisImage.CIS_SET_CISRESE2));
    }
}