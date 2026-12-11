package com.fernandozalazar.iosnotes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.ContextMenu;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int MENU_PIN = 1;
    private static final int MENU_TRASH = 2;
    private static final int MENU_RESTORE = 3;
    private static final int MENU_DELETE = 4;

    private ThemeHelper theme;
    private List<Note> allNotes = new ArrayList<Note>();
    private List<Note> visibleNotes = new ArrayList<Note>();
    private NoteAdapter adapter;
    private ListView listView;
    private EditText searchEdit;
    private TextView emptyView;
    private TextView counterView;
    private TextView titleView;
    private TextView notesTab;
    private TextView trashTab;
    private TextView themeButton;
    private TextView emptyTrashButton;
    private ImageButton composeButton;
    private boolean trashMode = false;
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        theme = ThemeHelper.get(this);
        ThemeHelper.applySystemBars(this, theme);
        allNotes = NoteStore.load(this);
        buildUi();
        registerForContextMenu(listView);
        refreshList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Recarga por si el editor guardó cambios o audios.
        allNotes = NoteStore.load(this);
        if (adapter != null) refreshList();
    }

    private int dp(int v) {
        return ThemeHelper.dp(this, v);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);
        ThemeHelper.applySystemBarPadding(root);

        // Cabecera
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(16), dp(20), dp(0));

        titleView = new TextView(this);
        titleView.setText("Notas");
        titleView.setTextColor(theme.text);
        titleView.setTextSize(32f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(titleView);

        // Buscador redondeado
        LinearLayout searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setBackground(ThemeHelper.roundedBg(theme.searchBg, dp(10)));
        searchBar.setPadding(dp(10), dp(2), dp(10), dp(2));
        LinearLayout.LayoutParams sbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sbParams.setMargins(0, dp(12), 0, 0);
        searchBar.setLayoutParams(sbParams);

        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageResource(R.drawable.ic_search);
        searchIcon.setColorFilter(theme.secondary);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        searchBar.addView(searchIcon, iconParams);

        searchEdit = new EditText(this);
        searchEdit.setBackgroundColor(Color.TRANSPARENT);
        searchEdit.setHint("Buscar");
        searchEdit.setHintTextColor(theme.secondary);
        searchEdit.setTextColor(theme.text);
        searchEdit.setTextSize(16f);
        searchEdit.setSingleLine(true);
        searchEdit.setPadding(dp(8), dp(8), dp(4), dp(8));
        searchBar.addView(searchEdit, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(searchBar);

        // Segmento Notas / Papelera
        LinearLayout segment = new LinearLayout(this);
        segment.setOrientation(LinearLayout.HORIZONTAL);
        segment.setBackground(ThemeHelper.roundedBg(theme.surface, dp(10)));
        segment.setPadding(dp(3), dp(3), dp(3), dp(3));
        LinearLayout.LayoutParams segParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segParams.setMargins(0, dp(12), 0, dp(10));
        segment.setLayoutParams(segParams);

        notesTab = makeTab("Notas");
        notesTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (trashMode) {
                    trashMode = false;
                    refreshList();
                }
            }
        });
        segment.addView(notesTab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        trashTab = makeTab("Papelera");
        trashTab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!trashMode) {
                    trashMode = true;
                    refreshList();
                }
            }
        });
        segment.addView(trashTab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(segment);
        root.addView(header);

        // Lista + estado vacío
        FrameLayout listFrame = new FrameLayout(this);
        listView = new ListView(this);
        listView.setBackgroundColor(Color.TRANSPARENT);
        listView.setDivider(new ColorDrawable(theme.separator));
        listView.setDividerHeight(dp(1));
        listView.setSelector(new ColorDrawable(ThemeHelper.argbWithAlpha(theme.accent, 60)));
        adapter = new NoteAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < visibleNotes.size()) {
                    openEditor(visibleNotes.get(position).id);
                }
            }
        });
        listFrame.addView(listView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        emptyView = new TextView(this);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setTextColor(theme.secondary);
        emptyView.setTextSize(16f);
        emptyView.setPadding(dp(32), dp(32), dp(32), dp(32));
        listFrame.addView(emptyView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        listView.setEmptyView(emptyView);
        root.addView(listFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Barra inferior
        View sep = new View(this);
        sep.setBackgroundColor(theme.separator);
        root.addView(sep, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(10), dp(6), dp(10), dp(6));
        bottom.setBackgroundColor(theme.bg);

        themeButton = new TextView(this);
        themeButton.setTextSize(15f);
        themeButton.setTextColor(theme.accentText);
        themeButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        themeButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int newMode = theme.dark ? ThemeHelper.MODE_LIGHT : ThemeHelper.MODE_DARK;
                ThemeHelper.saveMode(MainActivity.this, newMode);
                recreate();
            }
        });
        bottom.addView(themeButton);

        counterView = new TextView(this);
        counterView.setGravity(Gravity.CENTER);
        counterView.setTextColor(theme.secondary);
        counterView.setTextSize(13f);
        bottom.addView(counterView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        emptyTrashButton = new TextView(this);
        emptyTrashButton.setText("Vaciar");
        emptyTrashButton.setTextSize(15f);
        emptyTrashButton.setTextColor(theme.danger);
        emptyTrashButton.setTypeface(Typeface.DEFAULT_BOLD);
        emptyTrashButton.setPadding(dp(12), dp(10), dp(12), dp(10));
        emptyTrashButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmEmptyTrash();
            }
        });
        bottom.addView(emptyTrashButton);

        composeButton = new ImageButton(this);
        composeButton.setImageResource(R.drawable.ic_compose);
        composeButton.setBackground(ThemeHelper.roundedBg(theme.accent, dp(12)));
        composeButton.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams composeParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        composeButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Note n = new Note();
                allNotes.add(n);
                NoteStore.save(MainActivity.this, allNotes);
                openEditor(n.id);
            }
        });
        bottom.addView(composeButton, composeParams);

        root.addView(bottom);

        searchEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
            @Override public void afterTextChanged(Editable s) {
                query = s == null ? "" : s.toString().trim();
                refreshList();
            }
        });

        setContentView(root);
    }

    private TextView makeTab(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(15f);
        t.setPadding(dp(8), dp(7), dp(8), dp(7));
        return t;
    }

    private void updateTabs() {
        styleTab(notesTab, !trashMode);
        styleTab(trashTab, trashMode);
    }

    private void styleTab(TextView tab, boolean selected) {
        if (selected) {
            tab.setBackground(ThemeHelper.roundedBg(theme.dark ? 0xFF636366 : Color.WHITE, dp(8)));
            tab.setTextColor(theme.text);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            tab.setBackgroundColor(Color.TRANSPARENT);
            tab.setTextColor(theme.secondary);
            tab.setTypeface(Typeface.DEFAULT);
        }
    }

    private void openEditor(long noteId) {
        Intent intent = new Intent(this, EditorActivity.class);
        intent.putExtra(EditorActivity.EXTRA_NOTE_ID, noteId);
        startActivity(intent);
    }

    private void refreshList() {
        visibleNotes = new ArrayList<Note>();
        String q = query == null ? "" : query.toLowerCase(Locale.getDefault());
        for (int i = 0; i < allNotes.size(); i++) {
            Note n = allNotes.get(i);
            if (trashMode ? !n.trashed : n.trashed) continue;
            if (q.length() > 0) {
                String hay = (Note.safe(n.title) + "\n" + Note.safe(n.body))
                        .toLowerCase(Locale.getDefault());
                if (!hay.contains(q)) continue;
            }
            visibleNotes.add(n);
        }
        Collections.sort(visibleNotes, new Comparator<Note>() {
            @Override public int compare(Note a, Note b) {
                if (trashMode) {
                    long ta = a.trashedAt > 0 ? a.trashedAt : a.modifiedAt;
                    long tb = b.trashedAt > 0 ? b.trashedAt : b.modifiedAt;
                    return Long.compare(tb, ta);
                }
                if (a.pinned && !b.pinned) return -1;
                if (!a.pinned && b.pinned) return 1;
                if (a.pinned && b.pinned) {
                    long pa = a.pinnedAt > 0 ? a.pinnedAt : a.modifiedAt;
                    long pb = b.pinnedAt > 0 ? b.pinnedAt : b.modifiedAt;
                    int byPin = Long.compare(pb, pa);
                    if (byPin != 0) return byPin;
                }
                return Long.compare(b.modifiedAt, a.modifiedAt);
            }
        });
        if (adapter != null) adapter.notifyDataSetChanged();

        titleView.setText(trashMode ? "Papelera" : "Notas");
        updateTabs();

        int totalInMode = 0;
        for (int i = 0; i < allNotes.size(); i++) {
            if (trashMode ? allNotes.get(i).trashed : !allNotes.get(i).trashed) totalInMode++;
        }
        if (trashMode) {
            counterView.setText(totalInMode == 1 ? "1 nota en la papelera" : totalInMode + " notas en la papelera");
        } else {
            counterView.setText(totalInMode == 1 ? "1 nota" : totalInMode + " notas");
        }

        composeButton.setVisibility(trashMode ? View.GONE : View.VISIBLE);
        emptyTrashButton.setVisibility(trashMode ? View.VISIBLE : View.GONE);
        themeButton.setText(theme.dark ? "Claro" : "Oscuro");

        if (query != null && query.length() > 0) {
            emptyView.setText("Sin resultados");
        } else if (trashMode) {
            emptyView.setText("Papelera vacía\n\nLas notas que muevas a la papelera aparecerán aquí");
        } else if (totalInMode == 0) {
            emptyView.setText("Sin notas\n\nToca el botón de composición para crear la primera");
        }
    }

    // ---- Menú contextual (pulsación larga) ----
    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        if (!(menuInfo instanceof AdapterView.AdapterContextMenuInfo)) return;
        int pos = ((AdapterView.AdapterContextMenuInfo) menuInfo).position;
        if (pos < 0 || pos >= visibleNotes.size()) return;
        Note n = visibleNotes.get(pos);
        menu.setHeaderTitle(n.displayTitle());
        if (trashMode) {
            menu.add(Menu.NONE, MENU_RESTORE, 0, "Restaurar");
            menu.add(Menu.NONE, MENU_DELETE, 1, "Borrar definitivamente");
        } else {
            menu.add(Menu.NONE, MENU_PIN, 0, n.pinned ? "Desfijar nota" : "Fijar nota");
            menu.add(Menu.NONE, MENU_TRASH, 1, "Mover a la papelera");
        }
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info =
                (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        if (info == null) return super.onContextItemSelected(item);
        int pos = info.position;
        if (pos < 0 || pos >= visibleNotes.size()) return super.onContextItemSelected(item);
        Note n = visibleNotes.get(pos);
        switch (item.getItemId()) {
            case MENU_PIN:
                togglePin(n);
                return true;
            case MENU_TRASH:
                moveToTrash(n);
                return true;
            case MENU_RESTORE:
                restore(n);
                return true;
            case MENU_DELETE:
                confirmDeleteForever(n);
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }

    private void togglePin(Note n) {
        n.pinned = !n.pinned;
        n.pinnedAt = n.pinned ? System.currentTimeMillis() : 0;
        NoteStore.save(this, allNotes);
        refreshList();
        Toast.makeText(this, n.pinned ? "Nota fijada" : "Nota desfijada", Toast.LENGTH_SHORT).show();
    }

    private void moveToTrash(Note n) {
        n.trashed = true;
        n.trashedAt = System.currentTimeMillis();
        n.pinned = false;
        n.pinnedAt = 0;
        NoteStore.save(this, allNotes);
        refreshList();
    }

    private void restore(Note n) {
        n.trashed = false;
        n.trashedAt = 0;
        NoteStore.save(this, allNotes);
        refreshList();
    }

    private void deleteForever(Note n) {
        NoteStore.deleteAudioFile(this, n);
        allNotes.remove(n);
        NoteStore.save(this, allNotes);
        refreshList();
    }

    private AlertDialog.Builder themedDialog() {
        int style = theme.dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
        return new AlertDialog.Builder(this, style);
    }

    private void confirmDeleteForever(final Note n) {
        themedDialog()
                .setTitle("Borrar definitivamente")
                .setMessage("Se borrará «" + n.displayTitle() + "» para siempre, incluido su audio si tiene. Esta acción no se puede deshacer.")
                .setPositiveButton("Borrar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        deleteForever(n);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void confirmEmptyTrash() {
        int count = 0;
        for (int i = 0; i < allNotes.size(); i++) if (allNotes.get(i).trashed) count++;
        if (count == 0) {
            Toast.makeText(this, "La papelera ya está vacía", Toast.LENGTH_SHORT).show();
            return;
        }
        themedDialog()
                .setTitle("Vaciar papelera")
                .setMessage("Se borrarán definitivamente " + count + (count == 1 ? " nota" : " notas")
                        + " y sus audios. Esta acción no se puede deshacer.")
                .setPositiveButton("Vaciar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        for (int i = allNotes.size() - 1; i >= 0; i--) {
                            Note n = allNotes.get(i);
                            if (n.trashed) {
                                NoteStore.deleteAudioFile(MainActivity.this, n);
                                allNotes.remove(i);
                            }
                        }
                        NoteStore.save(MainActivity.this, allNotes);
                        refreshList();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---- Formato de fecha estilo iOS ----
    static String formatListDate(long time) {
        if (time <= 0) return "";
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(time);
        boolean sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR);
        if (sameDay) {
            return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(time));
        }
        Calendar yesterday = (Calendar) now.clone();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)) {
            return "Ayer";
        }
        if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR)) {
            return new SimpleDateFormat("d MMM", new Locale("es", "ES")).format(new Date(time));
        }
        return new SimpleDateFormat("d MMM yyyy", new Locale("es", "ES")).format(new Date(time));
    }

    // ---- Adaptador de filas ----
    private class NoteAdapter extends BaseAdapter {
        @Override public int getCount() {
            return visibleNotes.size();
        }

        @Override public Object getItem(int position) {
            return visibleNotes.get(position);
        }

        @Override public long getItemId(int position) {
            return visibleNotes.get(position).id;
        }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(20), dp(12), dp(20), dp(12));
                row.setBackgroundColor(theme.bg);

                LinearLayout titleRow = new LinearLayout(MainActivity.this);
                titleRow.setOrientation(LinearLayout.HORIZONTAL);
                titleRow.setGravity(Gravity.CENTER_VERTICAL);

                ImageView pinIcon = new ImageView(MainActivity.this);
                pinIcon.setImageResource(R.drawable.ic_pin);
                pinIcon.setColorFilter(theme.accentText);
                LinearLayout.LayoutParams pinParams = new LinearLayout.LayoutParams(dp(14), dp(14));
                pinParams.setMargins(0, 0, dp(6), 0);
                titleRow.addView(pinIcon, pinParams);

                TextView title = new TextView(MainActivity.this);
                title.setTextSize(17f);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setTextColor(theme.text);
                title.setSingleLine(true);
                title.setEllipsize(TextUtils.TruncateAt.END);
                titleRow.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                ImageView waveIcon = new ImageView(MainActivity.this);
                waveIcon.setImageResource(R.drawable.ic_wave);
                waveIcon.setColorFilter(theme.accentText);
                LinearLayout.LayoutParams waveParams = new LinearLayout.LayoutParams(dp(16), dp(16));
                waveParams.setMargins(dp(8), 0, 0, 0);
                titleRow.addView(waveIcon, waveParams);

                TextView audioDuration = new TextView(MainActivity.this);
                audioDuration.setTextSize(13f);
                audioDuration.setTextColor(theme.secondary);
                LinearLayout.LayoutParams durParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                durParams.setMargins(dp(4), 0, 0, 0);
                titleRow.addView(audioDuration, durParams);

                row.addView(titleRow);

                TextView subtitle = new TextView(MainActivity.this);
                subtitle.setTextSize(14f);
                subtitle.setTextColor(theme.secondary);
                subtitle.setSingleLine(true);
                subtitle.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                subParams.setMargins(0, dp(3), 0, 0);
                row.addView(subtitle, subParams);

                h = new Holder();
                h.pinIcon = pinIcon;
                h.title = title;
                h.subtitle = subtitle;
                h.waveIcon = waveIcon;
                h.audioDuration = audioDuration;
                row.setTag(h);
                convertView = row;
            } else {
                h = (Holder) convertView.getTag();
            }

            Note n = visibleNotes.get(position);
            h.pinIcon.setVisibility(n.pinned && !trashMode ? View.VISIBLE : View.GONE);
            h.title.setText(n.displayTitle());
            String date = formatListDate(trashMode && n.trashedAt > 0 ? n.trashedAt : n.modifiedAt);
            String excerpt = n.excerpt();
            h.subtitle.setText(excerpt.length() > 0 ? date + "  " + excerpt : date);
            if (n.hasAudio()) {
                h.waveIcon.setVisibility(View.VISIBLE);
                h.audioDuration.setVisibility(View.VISIBLE);
                h.audioDuration.setText(Note.formatDuration(n.audioDurationMs));
            } else {
                h.waveIcon.setVisibility(View.GONE);
                h.audioDuration.setVisibility(View.GONE);
            }
            return convertView;
        }

        private class Holder {
            ImageView pinIcon;
            TextView title;
            TextView subtitle;
            ImageView waveIcon;
            TextView audioDuration;
        }
    }
}
