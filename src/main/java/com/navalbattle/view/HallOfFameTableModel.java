package com.navalbattle.view;

import com.navalbattle.service.GameRecord;

import javax.swing.table.AbstractTableModel;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * LEARNING NOTE: JTable is itself MVC! The {@link javax.swing.JTable} is the view,
 * and this {@link AbstractTableModel} is its model: it answers "how many rows?",
 * "what's in cell (r, c)?". Swap the data, call {@code fireTableDataChanged()}, done.
 */
public class HallOfFameTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"#", "Winner", "Flag", "Defeated", "Shots", "Accuracy", "Time", "Date"};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final List<GameRecord> rows = new ArrayList<>();

    public void setRecords(List<GameRecord> records) {
        rows.clear();
        rows.addAll(records);
        fireTableDataChanged();
    }

    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int column) { return COLUMNS[column]; }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return columnIndex == 0 || columnIndex == 4 ? Integer.class : String.class;
    }

    @Override
    public Object getValueAt(int row, int col) {
        GameRecord r = rows.get(row);
        return switch (col) {
            case 0 -> row + 1;
            case 1 -> r.winner();
            case 2 -> r.winnerFlag();
            case 3 -> r.loser();
            case 4 -> r.shots();
            case 5 -> String.format("%.0f%%", r.accuracy());
            case 6 -> r.durationText();
            case 7 -> r.date().format(DATE);
            default -> "";
        };
    }
}
