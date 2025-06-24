package com.cluster.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.RatingBar
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import com.cluster.R
import com.cluster.databinding.DialogSurveyBinding
import com.cluster.databinding.LayoutBooleanBinding
import com.cluster.databinding.LayoutMultipleChoiceBinding
import com.cluster.databinding.LayoutRatingBinding
import com.cluster.core.data.model.SurveyQuestion
import com.cluster.core.data.model.SurveyQuestionType
import com.cluster.core.data.request.QuestionResponse
import com.cluster.core.ui.SimpleAdapter
import com.cluster.core.ui.widget.DialogListener
import com.cluster.core.ui.widget.DialogListenerBlock
import com.cluster.core.ui.widget.DialogOptionItem
import com.cluster.databinding.LayoutOpenEndedBinding


class SurveyDialog private constructor(context: Context, private val questions: List<SurveyQuestion>, surveyTitle: String, isCancellable : Boolean,  val onCloseButtonClicked: () -> Unit) :
    Dialog(context) {

    val answers: MutableList<QuestionResponse> = MutableList(questions.size) {
       QuestionResponse()
    }

    var listener: DialogListenerBlock<List<QuestionResponse>>? = null
        private set

    private var binding: DialogSurveyBinding = DataBindingUtil.inflate(
        LayoutInflater.from(context),
        R.layout.dialog_survey,
        null,
        false
    )

    init {
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setCanceledOnTouchOutside(false)
        setCancelable(false)

        setupRecyclerView()

        setContentView(binding.root)
        binding.btnClose.setOnClickListener {
            if(isCancellable){
                onCloseButtonClicked()
                dismiss()
            }
            else{
                Toast.makeText(context,"You cannot proceed without completing the survey. Please complete it and submit", Toast.LENGTH_LONG).show()
            }
        }
        binding.btnSubmit.setOnClickListener {
            onNext()
        }
        binding.title = surveyTitle
    }

    private fun setupRecyclerView() {
        binding.recyclerViewSurvey.layoutManager = LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false)
        binding.recyclerViewSurvey.adapter = SurveyAdapter(questions.toMutableList())
        PagerSnapHelper().attachToRecyclerView(binding.recyclerViewSurvey)
    }

    private fun onNext() {
        val surveyAdapter = SurveyAdapter(questions.toMutableList())
        val layoutManager = binding.recyclerViewSurvey.layoutManager as LinearLayoutManager
        val currentPosition = layoutManager.findFirstVisibleItemPosition()
        if (currentPosition == surveyAdapter.itemCount - 1) {
            DialogListener.create(listener!!).submit(this, answers)
            dismiss()
        }else{
            binding.recyclerViewSurvey.smoothScrollToPosition(currentPosition + 1)
        }
    }

    private fun highlightSelection(selected : Button, unselected: Button){
        selected.apply {
            setRoundedBackground(R.color.colorPrimary)
        }
        unselected.apply {
            setRoundedBackground(R.color.colorAccentTransparent)
        }
    }

    private fun resetSelection(selected : Button, unselected: Button){
        selected.apply {
            setRoundedBackground(R.color.colorAccentTransparent)
        }
        unselected.apply {
            setRoundedBackground(R.color.colorAccentTransparent)
        }
    }


    inner class SurveyAdapter(override var values: MutableList<SurveyQuestion>) :
        SimpleAdapter<ViewHolder, SurveyQuestion>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SurveyDialog.ViewHolder {
            val layoutRes = run {
                when(viewType){
                    1 -> R.layout.layout_multiple_choice
                    2 -> R.layout.layout_boolean
                    3 -> R.layout.layout_open_ended
                    else -> R.layout.layout_rating
                }
            }

            val binding: ViewDataBinding = DataBindingUtil.inflate(
                LayoutInflater.from(parent.context),
                layoutRes,
                parent,
                false
            )

            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: SurveyDialog.ViewHolder, position: Int) {
            val question = values[position]
            val answer = answers[position]
            answer.questionId = question.id

            with(holder.binding) {
                when (this) {
                    is LayoutRatingBinding -> {
                        if(answer.response == null){
                            ratingBar.rating = 0f
                        }
                        title = question.text
                        ratingBar.onRatingBarChangeListener =
                            RatingBar.OnRatingBarChangeListener { _, rating, _ ->
                                answer.response = rating.toString()
                            }
                    }

                    is LayoutMultipleChoiceBinding -> {
                        val options =
                            question.questionOptions?.map { DialogOptionItem(it.text) } ?: emptyList()

                        title = question.text?.lineSequence()?.firstOrNull() ?: ""
                        list.layoutManager = LinearLayoutManager(context)
                        list.adapter = SurveyMultipleChoiceAdapter(options.toMutableList(), onItemClick = {

                            answer.response = question.questionOptions?.get(it)?.text
                            onNext()
                        })
                    }

                    is LayoutBooleanBinding -> {
                        if(answer.response == null){
                            resetSelection(btnYes, btnNo)
                        }
                        title = question.text
                        btnYes.setOnClickListener {
                            answer.response = "Yes"
                            highlightSelection(btnYes, btnNo)
                            onNext()
                        }

                        btnNo.setOnClickListener {
                            answer.response = "No"
                            highlightSelection(btnNo, btnYes)
                            onNext()
                        }
                    }
                    is LayoutOpenEndedBinding -> {
                        if(answer.response == null){
                            answerText.setText("")
                        }
                        answerText.addTextChangedListener(object : TextWatcher {
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                                answer.response = s.toString()
                            }
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                            override fun afterTextChanged(s: Editable?) {}
                        })
                        title = question.text
                    }
                }
            }

        }

        override fun getItemViewType(position: Int): Int {
            return when (values[position].questionType) {
                SurveyQuestionType.MultipleChoice.value -> 1
                SurveyQuestionType.Boolean.value -> 2
                SurveyQuestionType.OpenEnded.value -> 3
                else -> 0
            }
        }
    }

    inner class ViewHolder(val binding: ViewDataBinding) : SimpleAdapter.ViewHolder(binding.root)

    companion object {

        fun create(
            context: Context,
            questions: List<SurveyQuestion>,
            surveyTitle : String,
            isCancellable: Boolean,
            onCloseButtonClicked: () -> Unit,
            newListener: DialogListenerBlock<List<QuestionResponse>>? = null
        ): SurveyDialog {
            return SurveyDialog(context, questions, surveyTitle, isCancellable, onCloseButtonClicked).apply { listener = newListener }
        }
    }
}

fun Button.setRoundedBackground(colorRes: Int, cornerRadiusDp: Float = 16f) {
    val drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = cornerRadiusDp * context.resources.displayMetrics.density
        setColor(ContextCompat.getColor(context, colorRes))
    }
    background = drawable
}

