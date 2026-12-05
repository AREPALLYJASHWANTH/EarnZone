package com.earnzone.app.ui.compete;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.TournamentItem;
import com.earnzone.app.data.model.TournamentParticipant;
import com.earnzone.app.databinding.ActivityTournamentDetailBinding;
import com.earnzone.app.databinding.ItemLeaderboardRowBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Tournament detail screen showing rules, Join button (calling joinTournament Cloud Function),
 * and live leaderboard from tournamentParticipants.
 */
public class TournamentDetailActivity extends BaseActivity {

    public static final String EXTRA_TOURNAMENT = "extra_tournament";

    private ActivityTournamentDetailBinding binding;
    private TournamentItem tournament;
    private LeaderboardAdapter leaderboardAdapter;
    private boolean alreadyJoined = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTournamentDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.tournamentDetailRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        tournament = (TournamentItem) getIntent().getSerializableExtra(EXTRA_TOURNAMENT);
        if (tournament == null) {
            finish();
            return;
        }

        binding.tvDetailTitle.setText(tournament.title != null ? tournament.title : "");
        binding.tvDetailPrize.setText(getString(R.string.prize_pool_format,
                UiUtils.formatCoinsWithLabel(this, tournament.prizePool)));
        String entry = tournament.entryFee > 0
                ? getString(R.string.entry_fee_format, UiUtils.formatCoinsWithLabel(this, tournament.entryFee))
                : getString(R.string.entry_free);
        binding.tvDetailEntry.setText(entry);
        binding.tvDetailRules.setText(
                (tournament.rules != null && !tournament.rules.trim().isEmpty())
                        ? tournament.rules
                        : (tournament.description != null ? tournament.description : getString(R.string.tournament_default_rules))
        );

        leaderboardAdapter = new LeaderboardAdapter();
        binding.rvLeaderboard.setLayoutManager(new LinearLayoutManager(this));
        binding.rvLeaderboard.setAdapter(leaderboardAdapter);

        binding.btnJoinTournament.setOnClickListener(v -> joinTournament());

        loadLeaderboard();
    }

    private void loadLeaderboard() {
        String uid = FirebaseAuth.getInstance().getUid();
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_TOURNAMENT_PARTICIPANTS)
                .whereEqualTo("tournamentId", tournament.id)
                .get()
                .addOnSuccessListener(snap -> {
                    List<TournamentParticipant> list = new ArrayList<>();
                    alreadyJoined = false;
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        TournamentParticipant p = d.toObject(TournamentParticipant.class);
                        if (p != null) {
                            p.id = d.getId();
                            if (uid != null && uid.equals(p.uid)) alreadyJoined = true;
                            list.add(p);
                        }
                    }
                    Collections.sort(list, (a, b) -> Long.compare(b.getDisplayScore(), a.getDisplayScore()));
                    leaderboardAdapter.setItems(list);

                    binding.btnJoinTournament.setEnabled(!alreadyJoined);
                    binding.btnJoinTournament.setText(alreadyJoined
                            ? R.string.tournament_already_joined
                            : R.string.action_join_tournament);

                    if (list.isEmpty()) {
                        binding.leaderboardEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.leaderboardEmpty.tvEmptyTitle.setText(R.string.empty_leaderboard_title);
                        binding.leaderboardEmpty.tvEmptySubtitle.setText(R.string.empty_leaderboard_sub);
                    } else {
                        binding.leaderboardEmpty.getRoot().setVisibility(View.GONE);
                    }
                });
    }

    private void joinTournament() {
        if (alreadyJoined) return;
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        binding.joinProgress.setVisibility(View.VISIBLE);
        binding.btnJoinTournament.setEnabled(false);

        getFunctionsClient().joinTournament(tournament.id, new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.joinProgress.setVisibility(View.GONE);
                UiUtils.showSnack(binding.getRoot(), getString(R.string.tournament_join_success));
                loadLeaderboard();
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.joinProgress.setVisibility(View.GONE);
                binding.btnJoinTournament.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(TournamentDetailActivity.this, e));
            }
        });
    }

    private static class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.VH> {
        private final List<TournamentParticipant> items = new ArrayList<>();

        void setItems(List<TournamentParticipant> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemLeaderboardRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            TournamentParticipant p = items.get(position);
            holder.b.tvRank.setText("#" + (position + 1));
            holder.b.tvLeaderName.setText(p.getDisplayName());
            holder.b.tvLeaderScore.setText(UiUtils.formatCoins(p.getDisplayScore()) + " pts");
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final ItemLeaderboardRowBinding b;
            VH(ItemLeaderboardRowBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
