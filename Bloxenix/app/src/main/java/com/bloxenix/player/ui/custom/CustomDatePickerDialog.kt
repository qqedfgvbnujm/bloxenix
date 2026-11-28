package com.bloxenix.player.ui.custom

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.NumberPicker
import com.bloxenix.player.R
import com.bloxenix.player.util.ThemeManager
import java.util.Calendar

class CustomDatePickerDialog(
    context: Context,
    private val initialYear: Int,
    private val initialMonth: Int, // 0-11
    private val initialDay: Int,
    private val onDateSelected: (year: Int, month: Int, day: Int) -> Unit
) : Dialog(context) {

    private lateinit var pickerDay: NumberPicker
    private lateinit var pickerMonth: NumberPicker
    private lateinit var pickerYear: NumberPicker

    private val monthNames = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_custom_date_picker)

        pickerDay = findViewById(R.id.pickerDay)
        pickerMonth = findViewById(R.id.pickerMonth)
        pickerYear = findViewById(R.id.pickerYear)

        // Setup Year range (1900 to current year)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        pickerYear.minValue = 1900
        pickerYear.maxValue = currentYear
        pickerYear.value = initialYear.coerceIn(1900, currentYear)

        // Setup Month range (0 to 11) with monthNames
        pickerMonth.minValue = 0
        pickerMonth.maxValue = 11
        pickerMonth.displayedValues = monthNames
        pickerMonth.value = initialMonth.coerceIn(0, 11)

        // Setup Day range based on initial month/year
        updateDaysRange(false)
        pickerDay.value = initialDay.coerceIn(pickerDay.minValue, pickerDay.maxValue)

        // Listeners for changes with overflow logic
        pickerYear.setOnValueChangedListener { _, _, _ ->
            if (isUpdating) return@setOnValueChangedListener
            updateDaysRange(true)
        }

        pickerMonth.setOnValueChangedListener { _, oldVal, newVal ->
            if (isUpdating) return@setOnValueChangedListener
            if (oldVal == 11 && newVal == 0) {
                // Dec -> Jan: increment year if possible
                if (pickerYear.value < pickerYear.maxValue) {
                    isUpdating = true
                    pickerYear.value = pickerYear.value + 1
                    isUpdating = false
                }
            } else if (oldVal == 0 && newVal == 11) {
                // Jan -> Dec: decrement year if possible
                if (pickerYear.value > pickerYear.minValue) {
                    isUpdating = true
                    pickerYear.value = pickerYear.value - 1
                    isUpdating = false
                }
            }
            updateDaysRange(true)
        }

        pickerDay.setOnValueChangedListener { _, oldVal, newVal ->
            if (isUpdating) return@setOnValueChangedListener
            val maxDay = pickerDay.maxValue
            val minDay = pickerDay.minValue

            if (oldVal == maxDay && newVal == minDay) {
                // Rolled forward past last day of month -> next month
                isUpdating = true
                val nextMonth = pickerMonth.value + 1
                if (nextMonth > 11) {
                    pickerMonth.value = 0
                    if (pickerYear.value < pickerYear.maxValue) {
                        pickerYear.value = pickerYear.value + 1
                    } else {
                        pickerMonth.value = 11
                        pickerDay.value = maxDay
                        isUpdating = false
                        return@setOnValueChangedListener
                    }
                } else {
                    pickerMonth.value = nextMonth
                }
                updateDaysRange(false)
                pickerDay.value = pickerDay.minValue
                isUpdating = false
            } else if (oldVal == minDay && newVal == maxDay) {
                // Rolled backward past 1st of month -> previous month
                isUpdating = true
                val prevMonth = pickerMonth.value - 1
                if (prevMonth < 0) {
                    pickerMonth.value = 11
                    if (pickerYear.value > pickerYear.minValue) {
                        pickerYear.value = pickerYear.value - 1
                    } else {
                        pickerMonth.value = 0
                        pickerDay.value = minDay
                        isUpdating = false
                        return@setOnValueChangedListener
                    }
                } else {
                    pickerMonth.value = prevMonth
                }
                updateDaysRange(false)
                pickerDay.value = pickerDay.maxValue
                isUpdating = false
            }
        }

        findViewById<Button>(R.id.btnCancelPicker).setOnClickListener { dismiss() }
        findViewById<Button>(R.id.btnConfirmPicker).setOnClickListener {
            onDateSelected(pickerYear.value, pickerMonth.value, pickerDay.value)
            dismiss()
        }

        ThemeManager.applyToDialog(this)
    }

    private fun updateDaysRange(adjustCurrentDay: Boolean) {
        val year = pickerYear.value
        val month = pickerMonth.value // 0-11
        val maxDays = getDaysInMonth(year, month)

        val currentDay = if (adjustCurrentDay) pickerDay.value else -1

        pickerDay.minValue = 1
        pickerDay.maxValue = maxDays

        if (adjustCurrentDay) {
            pickerDay.value = currentDay.coerceIn(1, maxDays)
        }
    }

    private fun getDaysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(year, month, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}
