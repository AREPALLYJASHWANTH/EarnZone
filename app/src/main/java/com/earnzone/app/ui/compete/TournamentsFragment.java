package com.earnzone.app.ui.compete;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseFragment;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.FeatureFlags;
import com.earnzone.app.data.model.TournamentItem;
import com.earnzone.app.databinding.FragmentTournamentsBinding;
import com.earnzone.app.databinding.ItemTournamentBinding;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

/**
 * Tournaments hub displaying active/upcoming tournaments plus quick cards for Lucky Draw and Levels/Achievements.
 */
public class TournamentsFragment extends BaseFragment {

    private FragmentTournamentsBinding binding;
    private TournamentAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentTournamentsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.cardShortcutLuckyDraw.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LuckyDrawActivity.class)));
        binding.cardShortcutLevels.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), LevelsAchievementsActivity.class)));

        getConfigManager().getFeatureFlagsLive().observe(getViewLifecycleOwner(), (FeatureFlags f) -> {
            if (binding == null || f == null) return;
            binding.cardShortcutLuckyDraw.setVisibility(f.luckyDraw ? View.VISIBLE : View.GONE);
            binding.cardShortcutLevels.setVisibility(f.levels ? View.VISIBLE : View.GONE);
        });

        adapter = new TournamentAdapter();
        binding.rvTournaments.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvTournaments.setAdapter(adapter);

        binding.swipeRefresh.setOnRefreshListener(this::loadTournaments);
        binding.tournError.btnRetry.setOnClickListener(v -> loadTournaments());

        loadTournaments();
    }

    private void loadTournaments() {
        if (binding == null) return;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.tournShimmer.getRoot().setVisibility(View.VISIBLE);
            binding.rvTournaments.setVisibility(View.GONE);
            binding.tournEmpty.getRoot().setVisibility(View.GONE);
            binding.tournError.getRoot().setVisibility(View.GONE);
        }

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_TOURNAMENTS)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    binding.swipeRefresh.setRefreshing(false);
                    binding.tournShimmer.getRoot().setVisibility(View.GONE);
                    binding.tournError.getRoot().setVisibility(View.GONE);

                    List<TournamentItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        TournamentItem t = d.toObject(TournamentItem.class);
                        if (t != null) {
                            t.id = d.getId();
                            if (t.endAt != null) t.endTimeMillis = t.endAt.toDate().getTime();
                            list.add(t);
                        }
                    }
                    if (list.isEmpty()) {
                        binding.rvTournaments.setVisibility(View.GONE);
                        binding.tournEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.tournEmpty.tvEmptyTitle.setText(R.string.empty_tournaments_title);
                        binding.tournEmpty.tvEmptySubtitle.setText(R.string.empty_tournaments_sub);
                    } else {
                        binding.tournEmpty.getRoot().setVisibility(View.GONE);
                        binding.rvTournaments.setVisibility(View.VISIBLE);
                        adapter.setItems(list);
                    }
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.swipeRefresh.setRefreshing(false);
                    binding.tournShimmer.getRoot().setVisibility(View.GONE);
                    binding.tournError.getRoot().setVisibility(View.VISIBLE);
                    binding.tournError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), e));
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private class TournamentAdapter extends RecyclerView.Adapter<TournamentAdapter.VH> {
        private final List<TournamentItem> items = new ArrayList<>();

        void setItems(List<TournamentItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemTournamentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            TournamentItem item = items.get(position);
            holder.b.tvTournamentTitle.setText(item.title != null ? item.title : "");
            holder.b.tvTournamentDesc.setText(item.description != null ? item.description : "");
            holder.b.tvTournamentPrize.setText(getString(
                    R.string.prize_pool_short,
                    UiUtils.formatCoinsWithLabel(requireContext(), item.prizePool)
            ));
            String entryLabel = item.entryFee > 0
                    ? getString(R.string.entry_fee_format, UiUtils.formatCoinsWithLabel(requireContext(), item.entryFee))
                    : getString(R.string.entry_free);
            holder.b.tvTournamentMeta.setText(entryLabel + " • " + item.participantsCount + " " + getString(R.string.players_label));

            View.OnClickListener openDetail = v -> {
                Intent i = new Intent(requireContext(), TournamentDetailActivity.class);
                i.putExtra(TournamentDetailActivity.EXTRA_TOURNAMENT, item);
                startActivity(i);
            };
            holder.b.getRoot().setOnClickListener(openDetail);
            holder.b.btnViewTournament.setOnClickListener(openDetail);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemTournamentBinding b;
            VH(ItemTournamentBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
