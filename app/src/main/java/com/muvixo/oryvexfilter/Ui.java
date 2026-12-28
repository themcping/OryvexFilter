package com.muvixo.oryvexfilter;

import static com.muvixo.oryvexfilter.MainActivity.*;

import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;
import java.util.function.Consumer;

/** Custom modern dark bottom-sheet and modal components — zero stock Android system dialogs. */
final class Ui {

  static Dialog sheet(
      MainActivity a, String title, String subtitle, Consumer<LinearLayout> builder) {
    Dialog d = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
    if (d.getWindow() != null) {
      d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
      d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
      d.getWindow().setStatusBarColor(0x00000000);
      d.getWindow().setNavigationBarColor(0xff0b1222);
    }

    FrameLayout backdrop = new FrameLayout(a);
    backdrop.setBackgroundColor(0xCC030712);
    backdrop.setOnClickListener(v -> d.dismiss());

    LinearLayout panel = new LinearLayout(a);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    panel.setPadding(a.dp(20), a.dp(12), a.dp(20), a.dp(26));
    panel.setClickable(true);

    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xff0d1526);
    float r = a.dp(24);
    bg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
    bg.setStroke(Math.max(1, a.dp(1)), 0xff243554);
    panel.setBackground(bg);

    // Drag handle pill
    View handle = new View(a);
    handle.setBackground(a.shape(0xff334155, 4));
    LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(a.dp(40), a.dp(4));
    hlp.gravity = Gravity.CENTER_HORIZONTAL;
    hlp.bottomMargin = a.dp(14);
    panel.addView(handle, hlp);

    // Header row
    LinearLayout head = a.box(panel, true, 0, 0);
    LinearLayout titles = a.box(head, false, 0, 0);
    a.weighted(titles);
    a.txt(titles, title, 18, INK, true);
    if (subtitle != null && !subtitle.isEmpty()) a.txt(titles, subtitle, 12, BLUE, false);

    TextView close = a.txt(head, "×", 20, DIM, true);
    a.fixed(close);
    close.setGravity(Gravity.CENTER);
    close.setMinWidth(a.dp(36));
    close.setMinHeight(a.dp(36));
    close.setBackground(a.shape(0xff17223a, 18));
    a.tap(close, d::dismiss);

    View div = new View(a);
    div.setBackgroundColor(0x2838bdf8);
    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, a.dp(1)));
    dlp.topMargin = a.dp(8);
    dlp.bottomMargin = a.dp(10);
    panel.addView(div, dlp);

    ScrollView sv = new ScrollView(a);
    sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
    LinearLayout content = new LinearLayout(a);
    content.setOrientation(LinearLayout.VERTICAL);
    sv.addView(content);
    panel.addView(sv, new LinearLayout.LayoutParams(-1, -2));

    builder.accept(content);

    FrameLayout.LayoutParams plp =
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
    backdrop.addView(panel, plp);

    d.setContentView(backdrop);
    d.setCanceledOnTouchOutside(true);
    d.show();

    panel.setTranslationY(a.dp(140));
    panel.setAlpha(0f);
    panel
        .animate()
        .translationY(0f)
        .alpha(1f)
        .setDuration(220)
        .setInterpolator(new DecelerateInterpolator())
        .start();
    return d;
  }

  static void confirm(
      MainActivity a,
      String title,
      String message,
      String positiveLabel,
      boolean destructive,
      Runnable onPositive) {
    confirm(a, title, message, positiveLabel, destructive, onPositive, null, null);
  }

  static void confirm(
      MainActivity a,
      String title,
      String message,
      String positiveLabel,
      boolean destructive,
      Runnable onPositive,
      String neutralLabel,
      Runnable onNeutral) {
    final Dialog[] holder = new Dialog[1];
    holder[0] =
        sheet(
            a,
            title,
            null,
            body -> {
              a.txt(body, message, 14, DIM, false);
              if (neutralLabel != null && onNeutral != null) {
                a.btn(
                    body,
                    neutralLabel,
                    SUB,
                    () -> {
                      holder[0].dismiss();
                      onNeutral.run();
                    });
              }
              LinearLayout row = a.box(body, true, 0, 0);
              ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = a.dp(12);
              a.btn(row, "Cancel", SUB, () -> holder[0].dismiss());
              TextView ok =
                  a.btn(
                      row,
                      positiveLabel,
                      destructive ? 0xff4c1d2e : MINT,
                      () -> {
                        holder[0].dismiss();
                        onPositive.run();
                      });
              if (destructive) ok.setTextColor(ROSE);
            });
  }

  static void menu(
      MainActivity a,
      String title,
      String subtitle,
      String[] labels,
      String[] descs,
      java.util.function.IntConsumer onPick) {
    final Dialog[] holder = new Dialog[1];
    holder[0] =
        sheet(
            a,
            title,
            subtitle,
            body -> {
              for (int i = 0; i < labels.length; i++) {
                int idx = i;
                LinearLayout item = a.box(body, true, 0xff142038, 14);
                GradientDrawable bg = a.shape(0xff142038, 14);
                bg.setStroke(Math.max(1, a.dp(1)), 0xff223252);
                item.setBackground(bg);
                ((LinearLayout.LayoutParams) item.getLayoutParams()).topMargin = a.dp(8);

                LinearLayout col = a.box(item, false, 0, 0);
                a.weighted(col);
                a.txt(col, labels[i], 15, INK, true);
                if (descs != null && i < descs.length && descs[i] != null) {
                  a.txt(col, descs[i], 12, DIM, false);
                }
                TextView chev = a.txt(item, "›", 18, MINT, true);
                a.fixed(chev);
                a.tap(
                    item,
                    () -> {
                      holder[0].dismiss();
                      onPick.accept(idx);
                    });
              }
            });
  }

  static void picker(
      MainActivity a,
      String title,
      String[] labels,
      int selected,
      java.util.function.IntConsumer onPick) {
    final Dialog[] holder = new Dialog[1];
    holder[0] =
        sheet(
            a,
            title,
            "Select a value",
            body -> {
              for (int i = 0; i < labels.length; i++) {
                int idx = i;
                boolean active = i == selected;
                LinearLayout row = a.box(body, true, active ? 0xff112b3d : 0xff131d33, 13);
                GradientDrawable bg = a.shape(active ? 0xff112b3d : 0xff131d33, 14);
                bg.setStroke(Math.max(1, a.dp(1)), active ? MINT : 0xff1f2d47);
                row.setBackground(bg);
                ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = a.dp(7);

                a.weighted(a.txt(row, labels[i], 14, active ? MINT : INK, active));
                TextView dot = a.txt(row, active ? "●" : "○", 15, active ? MINT : DIM, true);
                a.fixed(dot);
                a.tap(
                    row,
                    () -> {
                      holder[0].dismiss();
                      onPick.accept(idx);
                    });
              }
            });
  }

  static void input(
      MainActivity a,
      String title,
      String hintText,
      String initial,
      String saveLabel,
      Consumer<String> onSave) {
    final Dialog[] holder = new Dialog[1];
    holder[0] =
        sheet(
            a,
            title,
            null,
            body -> {
              EditText et = new EditText(a);
              et.setText(initial == null ? "" : initial);
              et.setHint(hintText);
              et.setHintTextColor(DIM);
              et.setTextColor(INK);
              et.setTextSize(15);
              et.setSingleLine(true);
              et.setTypeface(a.regular);
              et.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12));
              GradientDrawable bg = a.shape(0xff090f1d, 14);
              bg.setStroke(Math.max(1, a.dp(1)), MINT);
              et.setBackground(bg);
              LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
              lp.topMargin = a.dp(6);
              lp.bottomMargin = a.dp(12);
              body.addView(et, lp);

              LinearLayout row = a.box(body, true, 0, 0);
              a.btn(row, "Cancel", SUB, () -> holder[0].dismiss());
              a.btn(
                  row,
                  saveLabel,
                  MINT,
                  () -> {
                    holder[0].dismiss();
                    onSave.accept(et.getText().toString().trim());
                  });
            });
  }
}
