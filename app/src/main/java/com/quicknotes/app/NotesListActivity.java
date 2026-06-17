package com.quicknotes.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Shows all saved notes. Tap any note to edit it.
 * Swipe left/right to delete. Active note marked with ● dot.
 */
public class NotesListActivity extends AppCompatActivity {

    private NoteStorage storage;
    private List<Note>  notes;
    private NoteAdapter adapter;
    private TextView    tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_notes_list);

        storage = new NoteStorage(this);

        // The decor view always receives insets on Android 15 edge-to-edge.
        // Setting the listener on topBar (a LinearLayout child) never fires
        // because LinearLayout doesn't dispatch insets to children.
        LinearLayout topBar = findViewById(R.id.topBar);
        final int initialPaddingLeft   = topBar.getPaddingLeft();
        final int initialPaddingRight  = topBar.getPaddingRight();
        final int initialPaddingBottom = topBar.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(getWindow().getDecorView(), (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            topBar.setPadding(initialPaddingLeft, statusBarHeight,
                    initialPaddingRight, initialPaddingBottom);
            return insets;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        tvEmpty = findViewById(R.id.tvEmpty);
        RecyclerView rv = findViewById(R.id.rvNotes);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setItemAnimator(null);

        notes   = storage.getAllNotes();
        adapter = new NoteAdapter();
        rv.setAdapter(adapter);
        updateEmptyState();

        // Swipe left or right to delete
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(RecyclerView r, RecyclerView.ViewHolder v,
                                  RecyclerView.ViewHolder t) { return false; }

            @Override
            public void onSwiped(RecyclerView.ViewHolder vh, int dir) {
                int pos  = vh.getAdapterPosition();
                Note del = notes.remove(pos);
                storage.deleteNote(del.id);
                adapter.notifyItemRemoved(pos);
                NoteWidgetProvider.refreshAll(NotesListActivity.this);
                updateEmptyState();
            }
        }).attachToRecyclerView(rv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        notes.clear();
        notes.addAll(storage.getAllNotes());
        adapter.notifyDataSetChanged();
        updateEmptyState();
    }

    private void updateEmptyState() {
        tvEmpty.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ── Adapter ───────────────────────────────────────────────────────────────

    class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.VH> {

        @Override
        public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_note, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(VH h, int pos) {
            Note note = notes.get(pos);

            String preview = note.text.trim();
            if (preview.isEmpty()) preview = "(empty note)";
            else if (preview.length() > 200) preview = preview.substring(0, 200) + "…";
            h.tvText.setText(preview);

            // Relative time
            long diff = System.currentTimeMillis() - note.updatedAt;
            if (diff < 60_000) {
                h.tvDate.setText("Just now");
            } else if (diff < 3_600_000) {
                h.tvDate.setText((diff / 60_000) + "m ago");
            } else if (diff < 86_400_000) {
                h.tvDate.setText(new SimpleDateFormat("h:mm a", Locale.getDefault())
                        .format(new Date(note.updatedAt)));
            } else {
                h.tvDate.setText(new SimpleDateFormat("d MMM", Locale.getDefault())
                        .format(new Date(note.updatedAt)));
            }

            // Active note indicator
            h.tvActive.setVisibility(
                    note.id.equals(storage.getActiveNoteId()) ? View.VISIBLE : View.GONE);

            // Tap row → make active and open write screen
            h.itemView.setOnClickListener(v -> {
                storage.setActiveNoteId(note.id);
                startActivity(new android.content.Intent(
                        NotesListActivity.this, QuickNoteActivity.class));
            });

            // Delete button
            h.btnDelete.setOnClickListener(v -> {
                int delPos = h.getAdapterPosition();
                if (delPos == RecyclerView.NO_ID) return;
                Note del = notes.remove(delPos);
                storage.deleteNote(del.id);
                notifyItemRemoved(delPos);
                NoteWidgetProvider.refreshAll(NotesListActivity.this);
                updateEmptyState();
            });
        }

        @Override public int getItemCount() { return notes.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView    tvText, tvDate, tvActive;
            ImageButton btnDelete;
            VH(View v) {
                super(v);
                tvText    = v.findViewById(R.id.tvNoteText);
                tvDate    = v.findViewById(R.id.tvNoteDate);
                tvActive  = v.findViewById(R.id.tvActive);
                btnDelete = v.findViewById(R.id.btnDelete);
            }
        }
    }
}
