package com.aleph.pointage

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class MonthDayItem(
    val date: LocalDate,
    val record: DayRecord,
    val settings: AppSettings,
    val isToday: Boolean
)

class DayAdapter(private val onClick: (LocalDate) -> Unit) :
    RecyclerView.Adapter<DayAdapter.VH>() {

    private var items: List<MonthDayItem> = emptyList()

    fun submit(newItems: List<MonthDayItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_month_day, parent, false)
        return VH(view, parent.context)
    }

    class VH(view: View, ctx: android.content.Context) : RecyclerView.ViewHolder(view) {
        val card: MaterialCardView = view as MaterialCardView
        val tvDayNum: TextView = view.findViewById(R.id.tvDayNum)
        val tvDow: TextView = view.findViewById(R.id.tvDow)
        val tvS1Value: TextView = view.findViewById(R.id.tvS1Value)
        val tvS1Late: TextView = view.findViewById(R.id.tvS1Late)
        val tvS2Value: TextView = view.findViewById(R.id.tvS2Value)
        val tvS2Late: TextView = view.findViewById(R.id.tvS2Late)
        val tvDayBadge: TextView = view.findViewById(R.id.tvDayBadge)
        val dowFormat: DateTimeFormatter = DateTimeFormatter.ofPattern(
            ctx.getString(R.string.date_pattern_dow),
            DataStore.uiLocale(ctx)
        )
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context
        val rec = item.record
        val s = item.settings
        val schoolDay = DataStore.isSchoolDay(item.date)

        holder.tvDayNum.text = item.date.dayOfMonth.toString()
        holder.tvDow.text = item.date.format(holder.dowFormat)

        if (item.isToday) {
            holder.tvDayNum.setTextColor(ContextCompat.getColor(ctx, R.color.white))
            holder.tvDayNum.setBackgroundResource(R.drawable.bg_day_today)
            holder.tvDayNum.setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 8), dp(ctx, 2))
            holder.card.strokeColor = ContextCompat.getColor(ctx, R.color.primary)
            holder.card.strokeWidth = dp(ctx, 2)
        } else {
            holder.tvDayNum.setTextColor(ContextCompat.getColor(ctx, R.color.primary))
            holder.tvDayNum.background = null
            holder.tvDayNum.setPadding(0, 0, 0, 0)
            holder.card.strokeColor = ContextCompat.getColor(ctx, R.color.stroke)
            holder.card.strokeWidth = dp(ctx, 1)
        }

        for (i in 0..1) {
            val session = rec.session(i)
            val valueView = if (i == 0) holder.tvS1Value else holder.tvS2Value
            val lateView = if (i == 0) holder.tvS1Late else holder.tvS2Late
            when {
                !schoolDay -> {
                    valueView.text = ctx.getString(R.string.rest_day)
                    valueView.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    lateView.visibility = View.GONE
                }
                session.arrival == null -> {
                    valueView.text = ctx.getString(R.string.present)
                    valueView.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    lateView.visibility = View.GONE
                }
                else -> {
                    val departure = session.departure ?: s.endOf(i)
                    valueView.text = "${DataStore.formatTime(session.arrival)} → ${DataStore.formatTime(departure)}"
                    valueView.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                    lateView.visibility = View.VISIBLE
                    val late = DataStore.sessionLate(session, i, s)
                    if (late > 0) {
                        lateView.text = "-$late"
                        lateView.setTextColor(ContextCompat.getColor(ctx, R.color.warning))
                        lateView.setBackgroundResource(R.drawable.bg_pill_warning)
                    } else {
                        lateView.text = "✓"
                        lateView.setTextColor(ContextCompat.getColor(ctx, R.color.success))
                        lateView.setBackgroundResource(R.drawable.bg_pill_success)
                    }
                }
            }
        }

        val total = DataStore.sessionLate(rec.s1, 0, s) + DataStore.sessionLate(rec.s2, 1, s)
        when {
            !schoolDay || !rec.isPointed() -> {
                holder.tvDayBadge.visibility = View.GONE
            }
            total > 0 -> {
                holder.tvDayBadge.text = "-$total"
                holder.tvDayBadge.setTextColor(ContextCompat.getColor(ctx, R.color.warning))
                holder.tvDayBadge.setBackgroundResource(R.drawable.bg_pill_warning)
                holder.tvDayBadge.visibility = View.VISIBLE
            }
            else -> {
                holder.tvDayBadge.text = "✓"
                holder.tvDayBadge.setTextColor(ContextCompat.getColor(ctx, R.color.success))
                holder.tvDayBadge.setBackgroundResource(R.drawable.bg_pill_success)
                holder.tvDayBadge.visibility = View.VISIBLE
            }
        }

        holder.card.setOnClickListener { onClick(item.date) }
    }

    private fun dp(ctx: android.content.Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).toInt()
}
