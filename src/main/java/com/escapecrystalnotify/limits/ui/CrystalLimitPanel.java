package com.escapecrystalnotify.limits.ui;

import com.escapecrystalnotify.limits.CrystalLimits;
import com.escapecrystalnotify.location.areas.AreaDefinition;
import com.escapecrystalnotify.location.areas.AreaType;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.text.ParseException;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.DefaultFormatter;
import javax.swing.text.DefaultFormatterFactory;
import net.runelite.api.Quest;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

public final class CrystalLimitPanel extends PluginPanel
{
	private final CrystalLimits limits;
	private final Map<String, EncounterRow> rows = new LinkedHashMap<>();
	private final Map<AreaType, JLabel> headings = new EnumMap<>(AreaType.class);
	private final Map<AreaType, JPanel> sections = new EnumMap<>(AreaType.class);
	private final JPanel nearbyRows = createRowContainer();
	private final JLabel nearbyEmpty = new JLabel("No supported entrances nearby");
	private Set<AreaDefinition> nearbyBosses = Collections.emptySet();
	/** The account's completed quests: an encounter removed by one of them is not listed. */
	private Set<Quest> completedQuests = Collections.emptySet();
	private final JLabel noMatches = new JLabel("No matching encounters");
	private boolean refreshing;
	private Object displayedProfile;
	private String lastQuery = "";

	public CrystalLimitPanel(CrystalLimits limits, List<AreaDefinition> encounters, BiConsumer<Integer, JLabel> loadIcon)
	{
		this.limits = limits;
		addHeader();
		addSearchField();
		addNearbySection();
		addEncounterSection(AreaType.BOSS, "Bosses", encounters, loadIcon);
		addEncounterSection(AreaType.RAID, "Raids", encounters, loadIcon);
		noMatches.setVisible(false);
		add(noMatches);
		refresh();
	}

	private void addHeader()
	{
		add(new JLabel("<html><div style='width:150px'><b>Crystal limits</b><br>All values are in seconds.</div></html>"));
	}

	private void addSearchField()
	{
		JLabel searchLabel = new JLabel("Search bosses and raids");
		searchLabel.setBorder(new EmptyBorder(8, 0, 0, 0));
		IconTextField search = new IconTextField();
		search.setIcon(IconTextField.Icon.SEARCH);
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setBorder(new EmptyBorder(7, 0, 7, 0));
		searchLabel.setLabelFor(search);
		add(searchLabel);
		add(search);
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override public void insertUpdate(DocumentEvent e) { filter(search.getText()); }
			@Override public void removeUpdate(DocumentEvent e) { filter(search.getText()); }
			@Override public void changedUpdate(DocumentEvent e) { filter(search.getText()); }
		});
	}

	private void addEncounterSection(AreaType type, String title, List<AreaDefinition> encounters, BiConsumer<Integer, JLabel> loadIcon)
	{
		JLabel heading = new JLabel(title);
		heading.setBorder(new EmptyBorder(12, 0, 4, 0));
		headings.put(type, heading);
		add(heading);
		JPanel section = createRowContainer();
		sections.put(type, section);
		add(section);
		for (AreaDefinition encounter : encounters)
		{
			if (encounter.getType() != type) continue;
			EncounterRow row = new EncounterRow(encounter, loadIcon);
			rows.put(row.key, row);
			section.add(row);
		}
	}

	private static JPanel createRowContainer()
	{
		JPanel container = new JPanel(new DynamicGridLayout(0, 1, 0, 3));
		container.setOpaque(false);
		return container;
	}

	private void addNearbySection()
	{
		JLabel heading = new JLabel("Nearby");
		heading.setBorder(new EmptyBorder(12, 0, 4, 0));
		add(heading);
		nearbyRows.setVisible(false);
		add(nearbyRows);
		nearbyEmpty.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		add(nearbyEmpty);
	}

	public void setNearbyBosses(Set<AreaDefinition> nearby)
	{
		if (nearbyBosses.equals(nearby)) return;
		nearbyBosses = Set.copyOf(nearby);
		applyFilter();
	}

	/** Hides the encounters whose quest is among these completed ones, as they no longer warn. */
	public void setCompletedQuests(Set<Quest> completed)
	{
		if (completedQuests.equals(completed)) return;
		completedQuests = Set.copyOf(completed);
		applyFilter();
	}

	private void filter(String text)
	{
		String query = text.trim().toLowerCase(Locale.ROOT);
		if (query.equals(lastQuery)) return;
		lastQuery = query;
		applyFilter();
	}

	/**
	 * Puts each shown row in its section, nearby or its type's, in table order, and takes the hidden ones out:
	 * {@link DynamicGridLayout} keeps a cell for a hidden row, which would leave a gap in the list.
	 */
	private void applyFilter()
	{
		boolean bossesVisible = false;
		boolean raidsVisible = false;
		boolean nearbyVisible = false;
		Map<JPanel, Integer> next = new java.util.HashMap<>();
		for (EncounterRow row : rows.values())
		{
			boolean visible = row.encounter.isConsidered(completedQuests) && row.searchName.contains(lastQuery);
			row.setVisible(visible);
			boolean isNearby = nearbyBosses.contains(row.encounter);
			JPanel parent = !visible ? null : isNearby ? nearbyRows : sections.get(row.encounter.getType());
			if (row.getParent() != parent)
			{
				if (row.getParent() != null) row.getParent().remove(row);
				if (parent != null) parent.add(row);
			}
			if (parent == null) continue;
			parent.setComponentZOrder(row, next.merge(parent, 1, Integer::sum) - 1);
			if (isNearby) nearbyVisible = true;
			else if (row.encounter.getType() == AreaType.BOSS) bossesVisible = true;
			else raidsVisible = true;
		}
		headings.get(AreaType.BOSS).setVisible(bossesVisible);
		headings.get(AreaType.RAID).setVisible(raidsVisible);
		sections.get(AreaType.BOSS).setVisible(bossesVisible);
		sections.get(AreaType.RAID).setVisible(raidsVisible);
		nearbyRows.setVisible(nearbyVisible);
		nearbyEmpty.setText(nearbyBosses.isEmpty() ? "No supported entrances nearby" : "No nearby matches");
		nearbyEmpty.setVisible(!nearbyVisible);
		noMatches.setVisible(!bossesVisible && !raidsVisible && !nearbyVisible);
		revalidate();
		repaint();
	}

	private boolean ensureCurrentProfile()
	{
		if (CrystalLimits.sameProfile(displayedProfile, limits.profile())) return true;
		refresh();
		return false;
	}

	public void refresh()
	{
		refresh(null);
	}

	public void refresh(String key)
	{
		Object profile = limits.profile();
		boolean refreshAll = key == null || !CrystalLimits.sameProfile(displayedProfile, profile);
		refreshing = true;
		try
		{
			displayedProfile = profile;
			if (refreshAll)
			{
				rows.values().forEach(row -> row.refresh(true));
			}
			else
			{
				EncounterRow row = rows.get(key);
				if (row != null) row.refresh(false);
			}
		}
		finally
		{
			refreshing = false;
		}
	}

	private final class EncounterRow extends JPanel
	{
		private final AreaDefinition encounter;
		private final String key;
		private final String searchName;
		private final JSpinner spinner;
		private final JFormattedTextField input;

		private EncounterRow(AreaDefinition encounter, BiConsumer<Integer, JLabel> loadIcon)
		{
			super(new BorderLayout(6, 0));
			this.encounter = encounter;
			key = CrystalLimits.key(encounter);
			searchName = encounter.getName().toLowerCase(Locale.ROOT);
			setBackground(ColorScheme.DARKER_GRAY_COLOR);
			setBorder(new EmptyBorder(8, 6, 8, 8));
			spinner = encounter.hasCrystalLimit() ? createSpinner() : null;
			input = spinner == null ? null : ((JSpinner.NumberEditor) spinner.getEditor()).getTextField();
			if (input != null) configureInput();
			add(createIcon(loadIcon), BorderLayout.WEST);
			add(createDetails(), BorderLayout.CENTER);
		}

		private JLabel createIcon(BiConsumer<Integer, JLabel> loadIcon)
		{
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 32));
			loadIcon.accept(encounter.getPanelIcon(), icon);
			return icon;
		}

		private JPanel createDetails()
		{
			JPanel details = new JPanel(new BorderLayout(0, 6));
			details.setOpaque(false);
			details.add(wrappedLabel(encounter.getName()), BorderLayout.NORTH);
			if (spinner != null)
			{
				details.add(createEditor(), BorderLayout.CENTER);
			}
			else
			{
				JLabel unavailable = wrappedLabel("Entrance warning unavailable");
				unavailable.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
				details.add(unavailable, BorderLayout.CENTER);
			}
			return details;
		}

		private JLabel wrappedLabel(String text)
		{
			return new JLabel("<html><div style='width:112px'>" + text + "</div></html>");
		}

		private JSpinner createSpinner()
		{
			JSpinner spinner = new JSpinner(new SpinnerNumberModel(encounter.getDefaultLimitSeconds(),
				CrystalLimits.MIN_SECONDS, CrystalLimits.MAX_SECONDS, 1));
			spinner.setEditor(new JSpinner.NumberEditor(spinner, "0"));
			spinner.setPreferredSize(new Dimension(68, 24));
			return spinner;
		}

		private void configureInput()
		{
			input.setFormatterFactory(new DefaultFormatterFactory(new DefaultFormatter()
			{
				@Override public Object stringToValue(String text) throws ParseException
				{
					try
					{
						return CrystalLimits.parseSeconds(text);
					}
					catch (NumberFormatException e)
					{
						throw new ParseException("Enter whole seconds, at least " + CrystalLimits.MIN_SECONDS, 0);
					}
				}
			}));
			((DefaultFormatter) input.getFormatter()).setOverwriteMode(false);
			input.setFocusLostBehavior(JFormattedTextField.PERSIST);
			input.setToolTipText("Crystal limit in seconds (minimum: " + CrystalLimits.MIN_SECONDS
				+ ", maximum: " + CrystalLimits.MAX_SECONDS + ", default: " + encounter.getDefaultLimitSeconds() + ")");
			input.addActionListener(e -> commit());
			input.addFocusListener(new FocusAdapter()
			{
				@Override public void focusLost(FocusEvent e) { commit(); }
			});
			spinner.addChangeListener(e -> save());
		}

		private JPanel createEditor()
		{
			JPanel editor = new JPanel(new BorderLayout(8, 0));
			editor.setOpaque(false);
			editor.add(spinner, BorderLayout.WEST);
			JButton reset = new JButton("Reset");
			reset.setMargin(new Insets(0, 2, 0, 2));
			reset.setBorderPainted(false);
			reset.setContentAreaFilled(false);
			reset.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			reset.setToolTipText("Reset to " + encounter.getDefaultLimitSeconds() + " seconds");
			reset.addActionListener(e -> resetToDefault());
			editor.add(reset, BorderLayout.EAST);
			return editor;
		}

		private void save()
		{
			if (!refreshing && ensureCurrentProfile())
			{
				limits.set(encounter, (Integer) spinner.getValue(), displayedProfile);
			}
		}

		private void resetToDefault()
		{
			if (!ensureCurrentProfile()) return;
			spinner.setValue(encounter.getDefaultLimitSeconds());
			input.setValue(spinner.getValue());
		}

		private void commit()
		{
			if (refreshing || !ensureCurrentProfile()) return;
			try
			{
				spinner.commitEdit();
			}
			catch (ParseException | IllegalArgumentException e)
			{
				input.setValue(spinner.getValue());
			}
		}

		private void refresh(boolean force)
		{
			if (spinner == null) return;
			int value = limits.get(encounter);
			if (force || !spinner.getValue().equals(value))
			{
				spinner.setValue(value);
				input.setValue(value);
			}
		}
	}
}
