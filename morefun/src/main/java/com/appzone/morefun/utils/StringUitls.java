package com.appzone.morefun.utils;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

import com.morefun.yapi.engine.DeviceInfoConstrants;
import com.morefun.yapi.engine.DeviceServiceEngine;

import java.util.ArrayList;

public class StringUitls {

    private String transformAmount(String amount) {
        try {
            long lAmount = Long.parseLong(amount);
            amount = String.valueOf(lAmount * 100);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return amount;
    }

    public static <T> ArrayList<T> createArrayList(T... elements) {
        ArrayList<T> list = new ArrayList<T>();
        for (T element : elements) {
            list.add(element);
        }
        return list;
    }

    public static String getServiceCodeFromTrack2(String track2) {
        String ServiceCode24 = "";
        if (TextUtils.isEmpty(track2)){
            return "";
        }
        for (int i = 0; i < track2.length(); i++) {
            if (track2.charAt(i) == '=' || track2.charAt(i) == 'd' || track2.charAt(i) == 'D') {
                ServiceCode24 = track2.substring(i + 5, i + 5 + 3);
                break;
            }
        }
        return ServiceCode24;
    }


    private static final String[] HAS_KEYBOARD = {
            "H9",
            "MF960",
    };
    public static String getDeviceModel(DeviceServiceEngine deviceServiceEngine) {
        try {
            Bundle devInfo = deviceServiceEngine.getDevInfo();
            String model = devInfo.getString(DeviceInfoConstrants.COMMOM_MODEL);
            Log.d("TAG", "getDeviceModel: " + model);
            return model;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "";
    }
    public static boolean hasKeyboard(DeviceServiceEngine deviceServiceEngine) {
        for (String model : HAS_KEYBOARD) {
            if (getDeviceModel(deviceServiceEngine).contains(model)) {
                return true;
            }
        }
        return false;
    }

}
