package com.cluster.ui

import android.app.DatePickerDialog
import android.view.View
import android.widget.DatePicker
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Button
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R
import com.cluster.authentication.customDialog
import java.util.Calendar
import java.util.Date

/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 3/1/2019.
 * Appzone Ltd
 */

object Dialogs {
    interface PinChangeHandler {
        fun onSelectNumber(view: View) {
            onChange(
                when (view.id) {
                    R.id.number1 -> 1
                    R.id.number2 -> 2
                    R.id.number3 -> 3
                    R.id.number4 -> 4
                    R.id.number5 -> 5
                    R.id.number6 -> 6
                    R.id.number7 -> 7
                    R.id.number8 -> 8
                    R.id.number9 -> 9
                    else -> 0
                }
            )
        }

        fun onBackspacePressed(view: View)

        fun onEnterPressed(view: View)

        fun onChange(digit: Byte)
    }
}

@Composable
fun ReceiptDialog(
    onDismiss: () -> Unit,
    applyFilter : () -> Unit,
    from : String,
    to : String,
    selectedStatus : String
){
    customDialog(onDismiss = { onDismiss() },
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colorResource(id = R.color.design_default_color_background))
            ){
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ){
                    DateField( onValueChange = {}, label = "From", mDate = from, onDateChanged = {} )
                    DateField( onValueChange = {}, label = "To", mDate = to, onDateChanged = {})
                }
                DropdownField(selectedStatus, onOptionSelectedChanged = {})
                Button(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .padding(start=20.dp, end=20.dp, top=10.dp, bottom=5.dp)
                        .fillMaxWidth(),
                    onClick = {applyFilter()}
                ){
                    Text("Apply Filter")
                }
            }
        }
    )
}


@Composable
fun DateField(
    onValueChange : (value : String) -> Unit,
    label : String,
   mDate : String,
    onDateChanged : (value : String) -> Unit
){
    val mContext = LocalContext.current

    val mYear: Int
    val mMonth: Int
    val mDay: Int

    val mCalendar = Calendar.getInstance()

    mYear = mCalendar.get(Calendar.YEAR)
    mMonth = mCalendar.get(Calendar.MONTH)
    mDay = mCalendar.get(Calendar.DAY_OF_MONTH)

    mCalendar.time = Date()

    val mDatePickerDialog = DatePickerDialog(
        mContext,
        { _: DatePicker, mYear: Int, mMonth: Int, mDayOfMonth: Int ->
             onDateChanged("$mDayOfMonth/${mMonth+1}/$mYear")
        }, mYear, mMonth, mDay
    )


    OutlinedTextField(
        value = mDate,
        onValueChange = {
            onValueChange(it)
        },
        textStyle =  LocalTextStyle.current.copy(textAlign = TextAlign.Start, fontSize = 30.sp),
        shape = RoundedCornerShape(5.dp),
        label = {Text(label)},
        readOnly = true,
        singleLine = true,
        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier
            .width(140.dp)
            .padding(10.dp),
        trailingIcon = {
            IconButton(
                onClick = {
                    mDatePickerDialog.show()
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                )
            }
        }
    )
}

@Composable
fun DropdownField(
    selectedOption : String,
    onOptionSelectedChanged : (value : String) -> Unit
){
    var expanded = remember { mutableStateOf(false) }
    val options = listOf("Pending", "Failed", "Successful", "Reversed", "Third Party Failure", "Not Found")

    DropdownMenu(
        expanded = expanded.value,
        onDismissRequest = { expanded.value = false }
    ) {
        options.forEach { option ->
            DropdownMenuItem(
                onClick = {
                    onOptionSelectedChanged(option)
                    expanded.value = false
                }
            ) {
                Text(text = option)
            }
        }
    }
    OutlinedButton(
        onClick = { expanded.value = true },
        modifier = Modifier.fillMaxWidth()
            .padding(start=20.dp, end=20.dp, top=5.dp)

    ) {
        Text(text = selectedOption)
        IconButton(
            onClick = {
                expanded.value = true
            },
        ) {
            Icon(
                imageVector = Icons.Outlined.ArrowDropDown,
                contentDescription = null,
            )
        }
    }
}

//@Preview
//@Composable
//fun showReceiptDialog(){
//    ReceiptDialog(onDismiss = {}) {
//    }
//}