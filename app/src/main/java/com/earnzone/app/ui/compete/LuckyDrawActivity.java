package com.earnzone.app.ui.compete;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.LuckyDrawItem;
import com.earnzone.app.data.model.LuckyDrawTicket;
import com.earnzone.app.databinding.ActivityLuckyDrawBinding;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/**
 * Lucky Draw screen: ticket price, quantity selector, buyLuckyDrawTicket Cloud Function,
 * user's tickets, live countdown timer, and winners list.
 */
public class LuckyDrawActivity extends BaseActivity {

    private ActivityLuckyDrawBinding binding;
    private LuckyDrawItem currentDraw;
    private int quantity = 1;
    private CountDownTimer drawTimer;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLuckyDrawBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.luckyDrawRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.luckyError.btnRetry.setOnClickListener(v -> loadLuckyDraw());

        binding.btnQtyMinus.setOnClickListener(v -> {
            if (quantity > 1) {
                quantity--;
                updateQtyUi();
            }
        });
        binding.btnQtyPlus.setOnClickListener(v -> {
            int max = currentDraw != null && currentDraw.maxTicketsPerUser > 0 ? currentDraw.maxTicketsPerUser : 10;
            if (quantity < max) {
                quantity++;
                updateQtyUi();
            }
        });
        binding.btnBuyTickets.setOnClickListener(v -> buyTickets());

        loadLuckyDraw();
    }

    private void loadLuckyDraw() {
        binding.luckyShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.luckyContent.setVisibility(View.GONE);
        binding.luckyEmpty.getRoot().setVisibility(View.GONE);
        binding.luckyError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_LUCKY_DRAWS)
                .get()
                .addOnSuccessListener(snap -> {
                    binding.luckyShimmer.getRoot().setVisibility(View.GONE);
                    LuckyDrawItem chosen = null;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        LuckyDrawItem item = d.toObject(LuckyDrawItem.class);
                        if (item != null) {
                            item.id = d.getId();
                            if ("active".equalsIgnoreCase(item.status)) {
                                chosen = item;
                                break;
                            }
                            if (chosen == null) chosen = item;
                        }
                    }

                    if (chosen == null) {
                        binding.luckyEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.luckyEmpty.tvEmptyTitle.setText(R.string.empty_lucky_draw_title);
                        binding.luckyEmpty.tvEmptySubtitle.setText(R.string.empty_lucky_draw_sub);
                        return;
                    }

                    currentDraw = chosen;
                    bindDraw(chosen);
                    loadMyTickets(chosen.id);
                    binding.luckyContent.setVisibility(View.VISIBLE);
                })
                .addOnFailureListener(e -> {
                    binding.luckyShimmer.getRoot().setVisibility(View.GONE);
                    binding.luckyError.getRoot().setVisibility(View.VISIBLE);
                    binding.luckyError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void bindDraw(LuckyDrawItem draw) {
        binding.tvDrawTitle.setText(draw.title != null ? draw.title : getString(R.string.lucky_draw_title));
        binding.tvDrawPrize.setText(UiUtils.formatCoinsWithLabel(this, draw.prizeCoins));
        updateQtyUi();

        Timestamp endTs = draw.getEffectiveEnd();
        if (drawTimer != null) drawTimer.cancel();
        if (endTs != null) {
            long rem = endTs.toDate().getTime() - System.currentTimeMillis();
            if (rem > 0) {
                drawTimer = new CountDownTimer(rem, 1000L) {
                    @Override
                    public void onTick(long ms) {
                        binding.tvDrawCountdown.setText(getString(R.string.draw_ends_in_format, UiUtils.formatCountdown(ms)));
                    }

                    @Override
                    public void onFinish() {
                        binding.tvDrawCountdown.setText(R.string.draw_ended);
                    }
                }.start();
            } else {
                binding.tvDrawCountdown.setText(R.string.draw_ended);
            }
        } else {
            binding.tvDrawCountdown.setText(R.string.draw_live_now);
        }

        if (draw.winners != null && !draw.winners.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            int rank = 1;
            for (Map<String, Object> w : draw.winners) {
                String name = w.get("name") != null ? String.valueOf(w.get("name")) : "Winner";
                Object prize = w.get("prize") != null ? w.get("prize") : w.get("coins");
                if (sb.length() > 0) sb.append("\n");
                sb.append("#").append(rank++).append(" ").append(name);
                if (prize != null) sb.append(" — ").append(prize).append(" ").append(getString(R.string.currency_label));
            }
            binding.tvWinnersList.setText(sb.toString());
        } else {
            binding.tvWinnersList.setText(R.string.lucky_winners_pending);
        }
    }

    private void updateQtyUi() {
        binding.tvTicketQty.setText(String.valueOf(quantity));
        long price = currentDraw != null ? currentDraw.ticketPrice : 0;
        binding.tvTicketPrice.setText(getString(R.string.ticket_price_format,
                UiUtils.formatCoinsWithLabel(this, price)));
        long total = price * quantity;
        binding.btnBuyTickets.setText(getString(R.string.action_buy_ticket_total,
                UiUtils.formatCoinsWithLabel(this, total)));
    }

    private void loadMyTickets(String drawId) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_LUCKY_DRAW_TICKETS)
                .whereEqualTo("drawId", drawId)
                .whereEqualTo("uid", uid)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        binding.tvMyTickets.setText(R.string.lucky_no_tickets_yet);
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        LuckyDrawTicket t = d.toObject(LuckyDrawTicket.class);
                        String num = (t != null && t.ticketNumber != null && !t.ticketNumber.isEmpty())
                                ? t.ticketNumber : d.getId();
                        if (sb.length() > 0) sb.append(", ");
                        sb.append("#").append(num);
                    }
                    binding.tvMyTickets.setText(getString(R.string.lucky_tickets_count_format, snap.size(), sb.toString()));
                });
    }

    private void buyTickets() {
        if (currentDraw == null) return;
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        binding.buyProgress.setVisibility(View.VISIBLE);
        binding.btnBuyTickets.setEnabled(false);

        getFunctionsClient().buyLuckyDrawTicket(currentDraw.id, quantity, new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.buyProgress.setVisibility(View.GONE);
                binding.btnBuyTickets.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), getString(R.string.lucky_ticket_purchased));
                loadMyTickets(currentDraw.id);
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.buyProgress.setVisibility(View.GONE);
                binding.btnBuyTickets.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(LuckyDrawActivity.this, e));
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (drawTimer != null) drawTimer.cancel();
    }
}
