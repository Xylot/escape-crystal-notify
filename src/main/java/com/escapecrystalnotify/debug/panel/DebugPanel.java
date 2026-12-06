package com.escapecrystalnotify.debug.panel;

import com.escapecrystalnotify.debug.DebugChangeLog;
import com.escapecrystalnotify.debug.DebugLine;
import com.escapecrystalnotify.debug.DebugSection;
import com.escapecrystalnotify.debug.DebugSnapshot;
import com.escapecrystalnotify.debug.DebugTopic;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

/**
 * The developer-mode side panel: every debug section, collapsible and searchable, with the rows that changed in
 * the last few ticks highlighted and a log of recent changes. It only draws while it is on screen and not frozen.
 * Every method runs on the Swing thread.
 */
public final class DebugPanel extends PluginPanel
{
	/** How many ticks a changed row stays highlighted. */
	static final int HIGHLIGHT_TICKS = 3;
	private static final int SHOWN_CHANGES = 100;
	/** Rows longer than this, label and value together, put the value on its own line. */
	private static final int INLINE_CHARACTERS = 34;
	/** In Swing's HTML units, which draw about a third wider than screen pixels. */
	private static final int TEXT_WIDTH = 145;
	private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
	private static final Font FONT = FontManager.getRunescapeSmallFont();
	private static final Color HIGHLIGHT = ColorScheme.DARKER_GRAY_HOVER_COLOR;

	private final Supplier<List<DebugChangeLog.Change>> changes;
	private final Runnable clearChanges;
	private final JLabel status = new JLabel("Waiting for the first game tick");
	private final JToggleButton freeze = new JToggleButton("Freeze");
	private final Map<DebugTopic, SectionView> views = new EnumMap<>(DebugTopic.class);
	private final SectionView logView;
	private final Set<DebugTopic> collapsed = EnumSet.noneOf(DebugTopic.class);
	private boolean logCollapsed;
	/** The game tick each row's value last changed on, by section and key. */
	private final Map<String, Integer> changedOnTick = new HashMap<>();
	private DebugSnapshot latest;
	private DebugSnapshot shown;
	private String query = "";

	public DebugPanel(Supplier<List<DebugChangeLog.Change>> changes, Runnable clearChanges)
	{
		this(changes, clearChanges, null, null);
	}

	/** The two capture runnables: DELETE BEFORE MERGE, with their buttons. Null leaves the buttons out. */
	public DebugPanel(Supplier<List<DebugChangeLog.Change>> changes, Runnable clearChanges, Runnable captureDocScreenshots,
		Runnable captureEquipmentScreenshots)
	{
		this.changes = changes;
		this.clearChanges = clearChanges;
		addHeader();
		addControls();
		if (captureDocScreenshots != null)
		{
			JPanel captures = new JPanel(new GridLayout(1, 2, 4, 0));
			captures.setOpaque(false);
			JButton capture = new JButton("Doc shots");
			capture.setToolTipText("Start or cancel the README/docs screenshot sweep. Carry an escape crystal "
				+ "with the inventory tab open.");
			capture.addActionListener(e -> captureDocScreenshots.run());
			JButton equipment = new JButton("Equipment shots");
			equipment.setToolTipText("Start or cancel the inventory screenshots again in the worn equipment tab. "
				+ "Wear the escape crystal and open the equipment tab first.");
			equipment.addActionListener(e -> captureEquipmentScreenshots.run());
			for (JButton button : new JButton[]{capture, equipment})
			{
				button.setFont(FONT);
				button.setFocusPainted(false);
				captures.add(button);
			}
			add(captures);
		}
		addSearch();
		for (DebugTopic topic : DebugTopic.values())
		{
			SectionView view = new SectionView(() -> toggle(topic));
			if (topic.isPanelOnly()) view.header.setToolTipText("Only on this panel, not the overlay");
			views.put(topic, view);
			add(view);
		}
		logView = new SectionView(() ->
		{
			logCollapsed = !logCollapsed;
			renderLog();
		});
		add(logView);
		// Some sections are long and rarely needed; start them closed.
		collapsed.add(DebugTopic.SAFEGUARDS);
		collapsed.add(DebugTopic.SELECTED_REGIONS);
	}

	/** Takes a new tick's snapshot. Draws it now when the panel is on screen and not frozen. */
	public void update(DebugSnapshot snapshot, List<DebugChangeLog.Change> newChanges)
	{
		for (DebugChangeLog.Change change : newChanges)
		{
			changedOnTick.put(change.getSection() + "|" + change.getKey(), change.getTick());
		}
		latest = snapshot;
		if (isShowing()) render();
	}

	@Override
	public void onActivate()
	{
		render();
	}

	private void render()
	{
		if (!freeze.isSelected() && latest != null) shown = latest;
		if (shown == null) return;
		status.setText((freeze.isSelected() ? "Frozen at tick " : "Tick ") + shown.getTick() + " · "
			+ TIME_FORMATTER.format(shown.getTime()));
		for (DebugSection section : shown.getSections())
		{
			renderSection(views.get(section.getTopic()), section);
		}
		renderLog();
		revalidate();
		repaint();
	}

	private void renderSection(SectionView view, DebugSection section)
	{
		boolean titleMatches = matches(section.getTitle());
		List<RowModel> rows = new ArrayList<>();
		String sectionName = DebugChangeLog.sectionName(section.getTitle());
		for (DebugLine line : section.getLines())
		{
			if (!line.isOnPanel()) continue;
			String text = line.getLabel() + " " + (line.getValue() == null ? "" : line.getValue())
				+ " " + (line.getGroup() == null ? "" : line.getGroup());
			if (!titleMatches && !matches(text)) continue;
			Integer changed = line.isNote() ? null : changedOnTick.get(sectionName + "|" + line.key());
			boolean highlight = changed != null && shown.getTick() - changed < HIGHLIGHT_TICKS;
			rows.add(line.isNote()
				? RowModel.note(line.getLabel(), panelColor(line.getColor()))
				: RowModel.row(line.getPlainLabel(), line.getValue(), panelColor(line.getColor()), highlight));
		}
		boolean visible = query.isEmpty() || !rows.isEmpty();
		view.setVisible(visible);
		if (!visible) return;
		boolean open = !collapsed.contains(section.getTopic()) || !query.isEmpty();
		view.show(section.getTitle(), open, rows);
	}

	private void renderLog()
	{
		List<DebugChangeLog.Change> all = changes.get();
		List<RowModel> rows = new ArrayList<>();
		for (DebugChangeLog.Change change : all)
		{
			if (rows.size() >= SHOWN_CHANGES * 2) break;
			String text = change.describe();
			if (!matches(text + " " + change.getSection())) continue;
			rows.add(RowModel.note("Tick " + change.getTick() + " · " + TIME_FORMATTER.format(change.getTime())
				+ " · " + change.getSection(), ColorScheme.LIGHT_GRAY_COLOR));
			rows.add(RowModel.note(text, change.getAfter() == null ? ColorScheme.PROGRESS_ERROR_COLOR : Color.WHITE));
		}
		if (rows.isEmpty()) rows.add(RowModel.note(query.isEmpty() ? "No changes yet" : "No matching changes", ColorScheme.LIGHT_GRAY_COLOR));
		logView.show("Change Log (" + all.size() + ")", !logCollapsed || !query.isEmpty(), rows);
	}

	private void toggle(DebugTopic topic)
	{
		if (!collapsed.remove(topic)) collapsed.add(topic);
		render();
	}

	private void addHeader()
	{
		JLabel title = new JLabel("Escape Crystal Debug");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		add(title);
		status.setFont(FONT);
		status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		add(status);
	}

	private void addControls()
	{
		JPanel controls = new JPanel(new GridLayout(1, 3, 4, 0));
		controls.setOpaque(false);
		freeze.setToolTipText("Stop updating the sections. The change log keeps recording.");
		freeze.addActionListener(e ->
		{
			freeze.setText(freeze.isSelected() ? "Resume" : "Freeze");
			render();
		});
		JButton copy = new JButton("Copy");
		copy.setToolTipText("Copy every section shown and the change log, for a bug report");
		copy.addActionListener(e -> copyToClipboard());
		JButton clear = new JButton("Clear");
		clear.setToolTipText("Clear the change log");
		clear.addActionListener(e ->
		{
			clearChanges.run();
			changedOnTick.clear();
			render();
		});
		for (javax.swing.AbstractButton button : new javax.swing.AbstractButton[]{freeze, copy, clear})
		{
			button.setFont(FONT);
			button.setFocusPainted(false);
			controls.add(button);
		}
		add(controls);
	}

	private void addSearch()
	{
		IconTextField search = new IconTextField();
		search.setIcon(IconTextField.Icon.SEARCH);
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setToolTipText("Filter rows by label, value or entrance");
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override public void insertUpdate(DocumentEvent e) { filter(search.getText()); }
			@Override public void removeUpdate(DocumentEvent e) { filter(search.getText()); }
			@Override public void changedUpdate(DocumentEvent e) { filter(search.getText()); }
		});
		add(search);
	}

	private void filter(String text)
	{
		String normalized = text.trim().toLowerCase(Locale.ROOT);
		if (normalized.equals(query)) return;
		query = normalized;
		render();
	}

	private boolean matches(String text)
	{
		return query.isEmpty() || text.toLowerCase(Locale.ROOT).contains(query);
	}

	private void copyToClipboard()
	{
		StringBuilder text = new StringBuilder();
		if (shown != null)
		{
			text.append("Escape Crystal Notify debug, tick ").append(shown.getTick()).append(" at ")
				.append(TIME_FORMATTER.format(shown.getTime())).append("\n\n").append(shown.toText());
		}
		text.append("== Change Log ==\n");
		for (DebugChangeLog.Change change : changes.get())
		{
			text.append("  [tick ").append(change.getTick()).append(' ').append(TIME_FORMATTER.format(change.getTime()))
				.append("] ").append(change.getSection()).append(": ").append(change.describe()).append('\n');
		}
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.toString()), null);
	}

	/** Softens the overlay's pure greens and reds, which are hard to read on the panel's grey. */
	private static Color panelColor(Color color)
	{
		if (Color.GREEN.equals(color)) return ColorScheme.PROGRESS_COMPLETE_COLOR;
		if (Color.RED.equals(color)) return ColorScheme.PROGRESS_ERROR_COLOR;
		return color;
	}

	private static String html(String text)
	{
		String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
		return "<html><div style='width:" + TEXT_WIDTH + "px'>" + escaped + "</div></html>";
	}

	/** What one line of a section looks like, compared between ticks to reuse its components. */
	private static final class RowModel
	{
		final boolean note;
		final String label;
		final String value;
		final Color color;
		final boolean highlight;
		final boolean stacked;

		private RowModel(boolean note, String label, String value, Color color, boolean highlight)
		{
			this.note = note;
			this.label = label;
			this.value = value;
			this.color = color;
			this.highlight = highlight;
			this.stacked = !note && label.length() + value.length() > INLINE_CHARACTERS;
		}

		static RowModel note(String text, Color color)
		{
			return new RowModel(true, text, null, color, false);
		}

		static RowModel row(String label, String value, Color color, boolean highlight)
		{
			return new RowModel(false, label, value, color, highlight);
		}

		/** Rows of the same shape can update in place. */
		boolean sameShape(RowModel other)
		{
			return note == other.note && stacked == other.stacked;
		}
	}

	/** A collapsible section: a clickable header and a body of rows. */
	private static final class SectionView extends JPanel
	{
		private final JLabel header = new JLabel();
		private final JPanel body = new JPanel(new DynamicGridLayout(0, 1, 0, 1));
		private final List<RowView> rows = new ArrayList<>();

		SectionView(Runnable onToggle)
		{
			super(new BorderLayout());
			setOpaque(false);
			header.setFont(FontManager.getRunescapeBoldFont());
			header.setForeground(ColorScheme.BRAND_ORANGE);
			header.setOpaque(true);
			header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			header.setBorder(new EmptyBorder(5, 6, 5, 6));
			header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			header.addMouseListener(new MouseAdapter()
			{
				@Override public void mouseClicked(MouseEvent e) { onToggle.run(); }
			});
			body.setOpaque(true);
			body.setBackground(ColorScheme.DARKER_GRAY_COLOR.darker());
			body.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
			add(header, BorderLayout.NORTH);
			add(body, BorderLayout.CENTER);
		}

		void show(String title, boolean open, List<RowModel> models)
		{
			header.setText((open ? "▾ " : "▸ ") + title);
			body.setVisible(open);
			if (!open) return;
			boolean reuse = rows.size() == models.size();
			for (int i = 0; reuse && i < models.size(); i++) reuse = rows.get(i).model.sameShape(models.get(i));
			if (!reuse)
			{
				body.removeAll();
				rows.clear();
				for (RowModel model : models)
				{
					RowView row = new RowView(model);
					rows.add(row);
					body.add(row);
				}
			}
			for (int i = 0; i < models.size(); i++) rows.get(i).set(models.get(i));
		}
	}

	/** One row: a note on its own, a label and value side by side, or a long value under its label. */
	private static final class RowView extends JPanel
	{
		private final JLabel left = new JLabel();
		private final JLabel right = new JLabel();
		private RowModel model;

		RowView(RowModel model)
		{
			super(new BorderLayout(6, 0));
			this.model = model;
			setBorder(new EmptyBorder(1, 2, 1, 2));
			left.setFont(FONT);
			right.setFont(FONT);
			left.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			if (model.note)
			{
				add(left, BorderLayout.CENTER);
			}
			else if (model.stacked)
			{
				add(left, BorderLayout.NORTH);
				add(right, BorderLayout.CENTER);
			}
			else
			{
				add(left, BorderLayout.WEST);
				add(right, BorderLayout.EAST);
			}
		}

		void set(RowModel next)
		{
			model = next;
			setOpaque(next.highlight);
			setBackground(HIGHLIGHT);
			if (next.note)
			{
				setText(left, html(next.label));
				left.setForeground(next.color);
				return;
			}
			setText(left, next.label);
			setText(right, next.stacked ? html(next.value) : next.value);
			right.setForeground(next.color);
			right.setToolTipText(next.value);
		}

		private static void setText(JLabel label, String text)
		{
			if (!text.equals(label.getText())) label.setText(text);
		}
	}
}
