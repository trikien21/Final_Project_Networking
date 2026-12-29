package client.ui.common;

import java.awt.*;
import javax.swing.*;

// Biểu mẫu bên phải: tiêu đề, các ô nhập có thanh cuộn và nút thao tác.
public class FormPanel extends JPanel {
    private final JPanel fields = new JPanel(new GridBagLayout());
    private final GridBagConstraints gbc = new GridBagConstraints();

    public FormPanel(String title) {
        super(new BorderLayout(0, 12));
        setPreferredSize(new Dimension(340, 0));
        setBackground(UITheme.BG_CARD);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UITheme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));

        JLabel heading = UITheme.createLabel(title);
        heading.setFont(UITheme.FONT_SUBTITLE);
        add(heading, BorderLayout.NORTH);

        fields.setBackground(UITheme.BG_CARD);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(UITheme.BG_CARD);
        wrapper.add(fields, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    public void addField(String label, Component input) {
        gbc.insets = new Insets(0, 0, 3, 0);
        fields.add(UITheme.createLabel(label), gbc);
        gbc.gridy++;
        addRow(input);
    }

    public JTextArea addTextArea(String label, int rows) {
        JTextArea area = new JTextArea(rows, 15);
        area.setFont(UITheme.FONT_BODY);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createLineBorder(UITheme.BORDER));
        addField(label, scroll);
        return area;
    }

    public void addRow(Component input) {
        gbc.insets = new Insets(0, 0, 8, 0);
        fields.add(input, gbc);
        gbc.gridy++;
    }

    public void setActions(JButton... buttons) {
        JPanel actions = new JPanel(new GridLayout(0, 2, 8, 8));
        actions.setBackground(UITheme.BG_CARD);
        for (JButton button : buttons) actions.add(button);
        add(actions, BorderLayout.SOUTH);
    }
}
