package com.bloxenix.player.util

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object DynamicXmlInflater {

    fun inflateXml(context: Context, xmlContent: String): View? {
        if (xmlContent.isBlank()) return null
        return try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(xmlContent.reader())

            var root: View? = null
            val viewStack = java.util.Stack<View>()

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tagName = parser.name
                        val view = createViewForTag(context, tagName)
                        if (view != null) {
                            applyAttributes(context, view, parser)

                            if (viewStack.isNotEmpty()) {
                                val parent = viewStack.peek()
                                if (parent is ViewGroup) {
                                    val lp = createLayoutParams(parent, parser)
                                    parent.addView(view, lp)
                                }
                            } else {
                                root = view
                            }

                            if (view is ViewGroup) {
                                viewStack.push(view)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (viewStack.isNotEmpty()) {
                            val top = viewStack.peek()
                            val tagShortName = parser.name.substringAfterLast('.')
                            val topShortName = top::class.java.simpleName
                            if (tagShortName.equals(topShortName, ignoreCase = true) || top is ViewGroup) {
                                viewStack.pop()
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            root
        } catch (e: Throwable) {
            android.util.Log.e("DynamicXmlInflater", "Error inflating XML", e)
            null
        }
    }

    private fun createViewForTag(context: Context, tag: String): View? {
        val shortName = tag.substringAfterLast('.')
        return when (shortName) {
            "LinearLayout" -> LinearLayout(context)
            "RelativeLayout" -> RelativeLayout(context)
            "FrameLayout", "ConstraintLayout" -> FrameLayout(context)
            "ScrollView", "NestedScrollView" -> ScrollView(context)
            "CardView" -> CardView(context)
            "TextView" -> TextView(context)
            "EditText" -> EditText(context)
            "Button" -> Button(context)
            "ImageButton" -> ImageButton(context)
            "ImageView", "CircleImageView" -> ImageView(context)
            "Switch", "SwitchMaterial" -> SwitchMaterial(context)
            "ProgressBar", "CircularProgressIndicator" -> ProgressBar(context)
            "RecyclerView" -> RecyclerView(context)
            "Space" -> Space(context)
            "ExpWheelView" -> com.bloxenix.player.ui.exp.ExpWheelView(context)
            else -> LinearLayout(context)
        }
    }

    private fun applyAttributes(context: Context, view: View, parser: XmlPullParser) {
        val density = context.resources.displayMetrics.density

        for (i in 0 until parser.attributeCount) {
            val name = parser.getAttributeName(i)
            val value = parser.getAttributeValue(i)

            when (name) {
                "id" -> {
                    val cleanId = value.substringAfter("/").substringAfter("+id/")
                    val resId = context.resources.getIdentifier(cleanId, "id", context.packageName)
                    if (resId != 0) {
                        view.id = resId
                    }
                }
                "orientation" -> {
                    if (view is LinearLayout) {
                        view.orientation = if (value == "horizontal") LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
                    }
                }
                "text" -> {
                    if (view is TextView) {
                        view.text = resolveText(context, value)
                    }
                }
                "textColor" -> {
                    if (view is TextView) {
                        parseColor(context, value)?.let { view.setTextColor(it) }
                    }
                }
                "textSize" -> {
                    if (view is TextView) {
                        val sp = parseDimensionPx(density, value)
                        if (sp > 0) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, sp)
                    }
                }
                "textStyle" -> {
                    if (view is TextView) {
                        when (value) {
                            "bold" -> view.setTypeface(null, Typeface.BOLD)
                            "italic" -> view.setTypeface(null, Typeface.ITALIC)
                            "bold|italic" -> view.setTypeface(null, Typeface.BOLD_ITALIC)
                            else -> view.setTypeface(null, Typeface.NORMAL)
                        }
                    }
                }
                "gravity" -> {
                    val g = parseGravity(value)
                    if (view is TextView) view.gravity = g
                    if (view is LinearLayout) view.gravity = g
                }
                "background" -> {
                    val color = parseColor(context, value)
                    if (color != null) {
                        view.setBackgroundColor(color)
                    } else if (value.startsWith("@drawable/") || value.startsWith("@mipmap/")) {
                        val resName = value.substringAfter("/")
                        val drawId = context.resources.getIdentifier(resName, "drawable", context.packageName)
                        if (drawId != 0) {
                            view.setBackgroundResource(drawId)
                        }
                    }
                }
                "src" -> {
                    if (view is ImageView) {
                        val resName = value.substringAfter("/")
                        val drawId = context.resources.getIdentifier(resName, "drawable", context.packageName)
                        val mipId = if (drawId == 0) context.resources.getIdentifier(resName, "mipmap", context.packageName) else 0
                        val targetId = if (drawId != 0) drawId else mipId
                        if (targetId != 0) {
                            view.setImageResource(targetId)
                        }
                    }
                }
                "tint" -> {
                    if (view is ImageView) {
                        parseColor(context, value)?.let { view.imageTintList = ColorStateList.valueOf(it) }
                    }
                }
                "padding" -> {
                    val p = parseDimensionPx(density, value).toInt()
                    view.setPadding(p, p, p, p)
                }
                "visibility" -> {
                    view.visibility = when (value) {
                        "gone" -> View.GONE
                        "invisible" -> View.INVISIBLE
                        else -> View.VISIBLE
                    }
                }
            }
        }
    }

    private fun createLayoutParams(parent: ViewGroup, parser: XmlPullParser): ViewGroup.LayoutParams {
        val density = parent.context.resources.displayMetrics.density
        var w = ViewGroup.LayoutParams.WRAP_CONTENT
        var h = ViewGroup.LayoutParams.WRAP_CONTENT
        var weight = 0f

        var marginLeft = 0
        var marginTop = 0
        var marginRight = 0
        var marginBottom = 0

        for (i in 0 until parser.attributeCount) {
            val name = parser.getAttributeName(i)
            val value = parser.getAttributeValue(i)

            when (name) {
                "layout_width" -> w = parseDimensionSpec(density, value)
                "layout_height" -> h = parseDimensionSpec(density, value)
                "layout_weight" -> weight = value.toFloatOrNull() ?: 0f
                "layout_margin" -> {
                    val m = parseDimensionPx(density, value).toInt()
                    marginLeft = m; marginTop = m; marginRight = m; marginBottom = m
                }
                "layout_marginStart", "layout_marginLeft" -> marginLeft = parseDimensionPx(density, value).toInt()
                "layout_marginTop" -> marginTop = parseDimensionPx(density, value).toInt()
                "layout_marginEnd", "layout_marginRight" -> marginRight = parseDimensionPx(density, value).toInt()
                "layout_marginBottom" -> marginBottom = parseDimensionPx(density, value).toInt()
            }
        }

        val lp = when (parent) {
            is LinearLayout -> LinearLayout.LayoutParams(w, h, weight)
            is FrameLayout -> FrameLayout.LayoutParams(w, h)
            is RelativeLayout -> RelativeLayout.LayoutParams(w, h)
            else -> ViewGroup.MarginLayoutParams(w, h)
        }

        if (lp is ViewGroup.MarginLayoutParams) {
            lp.setMargins(marginLeft, marginTop, marginRight, marginBottom)
        }
        return lp
    }

    private fun parseDimensionSpec(density: Float, valStr: String): Int {
        return when (valStr) {
            "match_parent", "fill_parent" -> ViewGroup.LayoutParams.MATCH_PARENT
            "wrap_content" -> ViewGroup.LayoutParams.WRAP_CONTENT
            else -> parseDimensionPx(density, valStr).toInt()
        }
    }

    private fun parseDimensionPx(density: Float, valStr: String): Float {
        val clean = valStr.replace("dp", "").replace("sp", "").replace("px", "").trim()
        val num = clean.toFloatOrNull() ?: return 0f
        return if (valStr.contains("px")) num else num * density
    }

    private fun parseColor(context: Context, valStr: String): Int? {
        if (valStr.startsWith("#")) {
            return try { Color.parseColor(valStr) } catch (_: Throwable) { null }
        }
        if (valStr.startsWith("@color/")) {
            val name = valStr.substringAfter("@color/")
            val resId = context.resources.getIdentifier(name, "color", context.packageName)
            if (resId != 0) {
                return try { context.getColor(resId) } catch (_: Throwable) { null }
            }
        }
        return null
    }

    private fun resolveText(context: Context, valStr: String): String {
        if (valStr.startsWith("@string/")) {
            val name = valStr.substringAfter("@string/")
            val resId = context.resources.getIdentifier(name, "string", context.packageName)
            if (resId != 0) {
                return try { context.getString(resId) } catch (_: Throwable) { valStr }
            }
        }
        return valStr
    }

    private fun parseGravity(valStr: String): Int {
        var g = Gravity.NO_GRAVITY
        if (valStr.contains("center_horizontal")) g = g or Gravity.CENTER_HORIZONTAL
        if (valStr.contains("center_vertical")) g = g or Gravity.CENTER_VERTICAL
        if (valStr.contains("center") && !valStr.contains("center_")) g = g or Gravity.CENTER
        if (valStr.contains("left")) g = g or Gravity.LEFT
        if (valStr.contains("right")) g = g or Gravity.RIGHT
        if (valStr.contains("top")) g = g or Gravity.TOP
        if (valStr.contains("bottom")) g = g or Gravity.BOTTOM
        return if (g == Gravity.NO_GRAVITY) Gravity.CENTER_VERTICAL else g
    }
}
