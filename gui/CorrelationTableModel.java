package gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.table.AbstractTableModel;
import network.RunSpec;

final class CorrelationTableModel extends AbstractTableModel {
    private static final long serialVersionUID = 1L;

    private final List<String> symbols = new ArrayList<>();
    private final List<List<Object>> coefficients = new ArrayList<>();

    CorrelationTableModel(RunSpec example) {
        for (var asset : example.assets()) {
            symbols.add(asset.symbol());
        }

        for (double[] values : example.correlation()) {
            List<Object> row = new ArrayList<>();
            for (double value : values) {
                row.add(value);
            }
            coefficients.add(row);
        }
    }

    @Override
    public int getRowCount() {
        return symbols.size();
    }

    @Override
    public int getColumnCount() {
        return symbols.size() + 1;
    }

    @Override
    public String getColumnName(int column) {
        return column == 0 ? "Actif" : symbols.get(column - 1);
    }

    @Override
    public Object getValueAt(int row, int column) {
        return column == 0
                ? symbols.get(row)
                : coefficients.get(row).get(column - 1);
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return column > row + 1;
    }

    @Override
    public void setValueAt(Object value, int row, int column) {
        if (isCellEditable(row, column)) {
            int other = column - 1;
            coefficients.get(row).set(other, value);
            coefficients.get(other).set(row, value);

            fireTableCellUpdated(row, column);
            fireTableCellUpdated(other, row + 1);
        }
    }

    void renameAsset(int row, String symbol) {
        symbols.set(row, symbol);
        fireTableCellUpdated(row, 0);
    }

    void addAsset(String symbol) {
        List<Object> newRow = new ArrayList<>(
                Collections.nCopies(symbols.size(), 0.0));

        newRow.add(1.0);

        for (List<Object> row : coefficients) {
            row.add(0.0);
        }

        coefficients.add(newRow);
        symbols.add(symbol);
        fireTableStructureChanged();
    }

    void removeAsset(int index) {
        symbols.remove(index);
        coefficients.remove(index);

        for (List<Object> row : coefficients) {
            row.remove(index);
        }

        fireTableStructureChanged();
    }

    void resetIdentity() {
        for (int i = 0; i < symbols.size(); i++) {
            for (int j = 0; j < symbols.size(); j++) {
                coefficients.get(i).set(j, i == j ? 1.0 : 0.0);
            }
        }

        fireTableDataChanged();
    }

    double[][] toMatrix() {
        int n = symbols.size();
        double[][] values = new double[n][n];

        for (int i = 0; i < n; i++) {
            values[i][i] = 1.0;

            for (int j = i + 1; j < n; j++) {
                String pair = symbols.get(i) + " / " + symbols.get(j);
                double value;

                try {
                    value = Double.parseDouble(
                            String.valueOf(coefficients.get(i).get(j))
                                    .strip().replace(',', '.'));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException(
                            "Corrélation invalide : " + pair, e);
                }

                values[i][j] = value;
                values[j][i] = value;
            }
        }

        return values;
    }
}