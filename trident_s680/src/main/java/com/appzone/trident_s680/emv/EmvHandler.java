package com.appzone.trident_s680.emv;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.widget.Toast;
import androidx.annotation.NonNull;

import com.appzone.trident_s680.R;
import com.appzone.trident_s680.util.LockUtils;
import com.trendit.basesdk.device.emv.EmvConstants;

public class EmvHandler extends Handler {
    private static final int MSG_ID_SHOW_CREDENTIAL_VERIFY_DIALOG = 0x01;
    public static final int MSG_ID_SHOW_PROMPT_DIALOG = 0x02;
    public static final int MSG_ID_SHOW_CALL_BANK_DIALOG = 0x03;
    public static final int MSG_ID_SHOW_REFERRAL_DIALOG = 0x04;
    public static final int MSG_ID_SHOW_AID_CHOOSE_DIALOG = 0x05;
    public static final int MSG_ID_SHOW_REMOVE_RF_CARD_DIALOG = 0x06;
    public static final int MSG_ID_HIDE_REMOVE_RF_CARD_DIALOG = 0x07;
    public static final int MSG_ID_SHOW_TOAST = 0x08;
    private final Context mContext;
    private int result;
    private AlertDialog rfRemoveDialog;
    public EmvHandler(Context context, Looper looper) {
        super(looper);
        this.mContext = context;
    }
    public int getResult() {
        return result;
    }
    @Override
    public void handleMessage(@NonNull Message msg) {
        super.handleMessage(msg);
        switch (msg.what) {
//            case MSG_ID_SHOW_CREDENTIAL_VERIFY_DIALOG: {
//                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
//                String[] idTypes = mContext.getResources().getStringArray(R.array.id_types);
//                builder.setTitle(mContext.getString(R.string.emv_credential) + idTypes[msg.arg1]);
//                builder.setMessage(mContext.getString(R.string.emv_credential_no) + msg.obj);
//                builder.setPositiveButton(mContext.getString(R.string.emv_correct), (dialog, which) -> {
//                    result = EmvConstants.App_Confirm_OK;
//                    LockUtils.toNotify();
//                });
//                builder.setNegativeButton(mContext.getString(R.string.emv_incorrect), (dialog, which) -> {
//                    dialog.dismiss();
//                    result = EmvConstants.App_Confirm_Cancel;
//                    LockUtils.toNotify();
//                });
//                builder.show();
//                break;
//            }
            case MSG_ID_SHOW_PROMPT_DIALOG: {
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(mContext.getString(R.string.emv_prompt));
                builder.setMessage((String) msg.obj);
                builder.setPositiveButton(mContext.getString(R.string.emv_ok), (dialog, which) -> {
                    result = EmvConstants.App_Confirm_OK;
                    LockUtils.toNotify();
                });
                builder.setNegativeButton(mContext.getString(R.string.emv_cancel), (dialog, which) -> {
                    dialog.dismiss();
                    result = EmvConstants.App_Confirm_Cancel;
                    LockUtils.toNotify();
                });
                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            }
            case MSG_ID_SHOW_CALL_BANK_DIALOG: {
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(mContext.getString(R.string.emv_pls_call_bank));
                builder.setMessage(mContext.getString(R.string.emv_card_no) + msg.obj);
                builder.setPositiveButton(mContext.getString(R.string.emv_continue), (dialog, which) -> LockUtils.toNotify());
                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            }
            case MSG_ID_SHOW_REFERRAL_DIALOG: {
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(mContext.getString(R.string.emv_referral));
                builder.setMessage(mContext.getString(R.string.emv_accept_transaction));
                builder.setPositiveButton(mContext.getString(R.string.emv_ok), (dialog, which) -> {
                    result = EmvConstants.App_Confirm_OK;
                    LockUtils.toNotify();
                });
                builder.setNegativeButton(mContext.getString(R.string.emv_cancel), (dialog, which) -> {
                    dialog.dismiss();
                    result = EmvConstants.App_Confirm_Cancel;
                    LockUtils.toNotify();
                });
                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            }
            case MSG_ID_SHOW_AID_CHOOSE_DIALOG: {
                result = 0;
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(mContext.getString(R.string.emv_app_select));
                builder.setSingleChoiceItems((String[]) msg.obj, result, (dialog, which) -> result = which);
                builder.setPositiveButton(mContext.getString(R.string.emv_ok), (dialog, which) ->
                        LockUtils.toNotify())
                ;
                builder.setNegativeButton(mContext.getString(R.string.emv_cancel), (dialog, which) -> {
                    dialog.dismiss();
                    LockUtils.toNotify();
                });
                AlertDialog dialog = builder.create();
                dialog.show();
                break;
            }
            case MSG_ID_SHOW_REMOVE_RF_CARD_DIALOG: {
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(mContext.getString(R.string.emv_prompt));
                builder.setMessage(mContext.getString(R.string.emv_pls_remove_card));
                rfRemoveDialog = builder.create();
                rfRemoveDialog.show();
                break;
            }
            case MSG_ID_HIDE_REMOVE_RF_CARD_DIALOG: {
                if (rfRemoveDialog != null) {
                    rfRemoveDialog.dismiss();
                    rfRemoveDialog = null;
                }
                break;
            }
            case MSG_ID_SHOW_TOAST: {
                Toast.makeText(mContext, (CharSequence) msg.obj, Toast.LENGTH_LONG).show();
                break;
            }
        }
    }
}