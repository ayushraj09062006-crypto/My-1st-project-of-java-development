import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;

public class QuizGame extends JFrame {

    private final String[] questions = {
        "Which language is used for Android development?",
        "Which keyword creates an object in Java?",
        "Which method is the entry point of Java?",
        "Which data type stores true or false?",
        "Which company developed Java?"
    };

    private final String[][] options = {
        {"Python", "Java", "C", "HTML"},
        {"class", "new", "static", "void"},
        {"start()", "run()", "main()", "init()"},
        {"int", "String", "boolean", "double"},
        {"Microsoft", "Google", "Sun Microsystems", "Apple"}
    };

    private final int[] answers = {1, 1, 2, 2, 2};

    private static final int QUESTION_TIME_SEC = 15;

    // Color Palette - Deep Midnight & Neon Violet/Cyan
    private static final Color BG_TOP = new Color(13, 15, 32);
    private static final Color BG_BOTTOM = new Color(22, 24, 52);
    private static final Color CARD_BG = new Color(28, 31, 62, 235);
    private static final Color CARD_BORDER = new Color(255, 255, 255, 24);
    private static final Color SURFACE_SOFT = new Color(40, 44, 82);
    private static final Color SURFACE_HOVER = new Color(54, 60, 108);
    private static final Color ACCENT_PURPLE = new Color(129, 98, 255);
    private static final Color ACCENT_CYAN = new Color(56, 189, 248);
    private static final Color TEXT_PRIMARY = new Color(245, 247, 255);
    private static final Color TEXT_MUTED = new Color(165, 173, 205);
    private static final Color SUCCESS_COLOR = new Color(34, 197, 94);
    private static final Color SUCCESS_BG = new Color(22, 101, 52, 210);
    private static final Color ERROR_COLOR = new Color(244, 63, 94);
    private static final Color ERROR_BG = new Color(136, 19, 55, 210);
    private static final Color WARNING_COLOR = new Color(250, 204, 21);

    private int currentQuestion = 0;
    private int score = 0;
    private int timedOutCount = 0;
    private long questionStartMs;
    private boolean questionLocked = false;

    private JPanel rootPanel;
    private JLabel progressTextLabel;
    private JLabel scoreValueLabel;
    private JLabel questionBadgeLabel;
    private JLabel questionLabel;
    private JLabel statusHintLabel;
    private SmoothProgressBar progressBar;
    private CircularTimerPanel timerRing;
    private OptionButton[] optionButtons = new OptionButton[4];

    private Timer countdownTimer;
    private Timer advanceTimer;

    private final String uiFontName;

    public QuizGame() {
        uiFontName = resolveFontName();

        setTitle("Pinnacle Labs — Java Quiz Challenge");
        setSize(820, 670);
        setMinimumSize(new Dimension(760, 620));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        rootPanel = new AmbientBackgroundPanel();
        rootPanel.setLayout(new BorderLayout());
        setContentPane(rootPanel);

        setupKeyboardShortcuts();
        buildQuizUI();
        loadQuestion();
        setVisible(true);
    }

    private String resolveFontName() {
        String[] preferred = {"Segoe UI", "Inter", "SF Pro Display", "SansSerif"};
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String candidate : preferred) {
            for (String font : available) {
                if (font.equalsIgnoreCase(candidate)) {
                    return font;
                }
            }
        }
        return Font.SANS_SERIF;
    }

    private Font font(int style, int size) {
        return new Font(uiFontName, style, size);
    }

    private void setupKeyboardShortcuts() {
        JRootPane root = getRootPane();
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();

        String[] keys = {"1", "2", "3", "4", "A", "B", "C", "D"};
        for (int i = 0; i < keys.length; i++) {
            final int optionIdx = i % 4;
            String actionKey = "selectOption" + i;
            im.put(KeyStroke.getKeyStroke(keys[i]), actionKey);
            am.put(actionKey, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (!questionLocked && currentQuestion < questions.length
                            && optionButtons[0] != null && optionButtons[0].isShowing()) {
                        checkAnswer(optionIdx);
                    }
                }
            });
        }
    }

    private void buildQuizUI() {
        stopTimers();
        rootPanel.removeAll();

        JPanel container = new JPanel();
        container.setOpaque(false);
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setBorder(new EmptyBorder(28, 42, 28, 42));

        // 1. Header Bar
        JPanel headerPanel = new JPanel(new BorderLayout(16, 0));
        headerPanel.setOpaque(false);
        headerPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));

        JPanel titleGroup = new JPanel();
        titleGroup.setOpaque(false);
        titleGroup.setLayout(new BoxLayout(titleGroup, BoxLayout.Y_AXIS));

        JLabel brandPill = new PillLabel("PINNACLE LABS", new Color(129, 98, 255, 42), ACCENT_CYAN);
        brandPill.setFont(font(Font.BOLD, 11));
        brandPill.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel heading = new JLabel("Java Quiz Challenge");
        heading.setFont(font(Font.BOLD, 28));
        heading.setForeground(TEXT_PRIMARY);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel("Sharpen your core Java fundamentals");
        subtitle.setFont(font(Font.PLAIN, 13));
        subtitle.setForeground(TEXT_MUTED);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        titleGroup.add(brandPill);
        titleGroup.add(Box.createVerticalStrut(6));
        titleGroup.add(heading);
        titleGroup.add(Box.createVerticalStrut(2));
        titleGroup.add(subtitle);

        // Right-side Timer Ring + Score Pill
        JPanel hudPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 4));
        hudPanel.setOpaque(false);

        JPanel scorePill = new RoundedPanel(16, new Color(36, 40, 78, 220), new Color(129, 98, 255, 90));
        scorePill.setLayout(new BoxLayout(scorePill, BoxLayout.Y_AXIS));
        scorePill.setBorder(new EmptyBorder(8, 18, 8, 18));

        JLabel scoreTitle = new JLabel("SCORE");
        scoreTitle.setFont(font(Font.BOLD, 10));
        scoreTitle.setForeground(TEXT_MUTED);
        scoreTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        scoreValueLabel = new JLabel("0 / " + questions.length);
        scoreValueLabel.setFont(font(Font.BOLD, 18));
        scoreValueLabel.setForeground(ACCENT_CYAN);
        scoreValueLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        scorePill.add(scoreTitle);
        scorePill.add(Box.createVerticalStrut(2));
        scorePill.add(scoreValueLabel);

        timerRing = new CircularTimerPanel();
        timerRing.setPreferredSize(new Dimension(64, 64));

        hudPanel.add(scorePill);
        hudPanel.add(timerRing);

        headerPanel.add(titleGroup, BorderLayout.WEST);
        headerPanel.add(hudPanel, BorderLayout.EAST);

        // 2. Progress Section
        JPanel progressSection = new JPanel();
        progressSection.setOpaque(false);
        progressSection.setLayout(new BoxLayout(progressSection, BoxLayout.Y_AXIS));
        progressSection.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        JPanel progressLabels = new JPanel(new BorderLayout());
        progressLabels.setOpaque(false);

        progressTextLabel = new JLabel("Question 1 of " + questions.length);
        progressTextLabel.setFont(font(Font.BOLD, 13));
        progressTextLabel.setForeground(TEXT_PRIMARY);

        JLabel shortcutHint = new JLabel("Keys 1-4 or A-D supported");
        shortcutHint.setFont(font(Font.PLAIN, 12));
        shortcutHint.setForeground(TEXT_MUTED);

        progressLabels.add(progressTextLabel, BorderLayout.WEST);
        progressLabels.add(shortcutHint, BorderLayout.EAST);

        progressBar = new SmoothProgressBar(questions.length);
        progressBar.setPreferredSize(new Dimension(100, 8));
        progressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));

        progressSection.add(progressLabels);
        progressSection.add(Box.createVerticalStrut(8));
        progressSection.add(progressBar);

        // 3. Question Card
        RoundedPanel questionCard = new RoundedPanel(22, CARD_BG, CARD_BORDER);
        questionCard.setLayout(new BorderLayout(0, 12));
        questionCard.setBorder(new EmptyBorder(24, 30, 26, 30));
        questionCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        questionCard.setPreferredSize(new Dimension(720, 150));

        JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        badgeRow.setOpaque(false);
        questionBadgeLabel = new PillLabel("QUESTION 01", new Color(129, 98, 255, 45), new Color(185, 168, 255));
        questionBadgeLabel.setFont(font(Font.BOLD, 11));
        badgeRow.add(questionBadgeLabel);

        questionLabel = new JLabel("", SwingConstants.CENTER);
        questionLabel.setFont(font(Font.BOLD, 21));
        questionLabel.setForeground(TEXT_PRIMARY);

        questionCard.add(badgeRow, BorderLayout.NORTH);
        questionCard.add(questionLabel, BorderLayout.CENTER);

        // 4. Options 2x2 Grid
        JPanel optionsGrid = new JPanel(new GridLayout(2, 2, 16, 16));
        optionsGrid.setOpaque(false);
        optionsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        optionsGrid.setPreferredSize(new Dimension(720, 172));

        String[] letters = {"A", "B", "C", "D"};
        for (int i = 0; i < 4; i++) {
            final int selected = i;
            optionButtons[i] = new OptionButton(letters[i]);
            optionButtons[i].setFont(font(Font.BOLD, 15));
            optionButtons[i].addActionListener(e -> checkAnswer(selected));
            optionsGrid.add(optionButtons[i]);
        }

        // 5. Footer Feedback Label
        statusHintLabel = new JLabel("Choose the best answer before time runs out", SwingConstants.CENTER);
        statusHintLabel.setFont(font(Font.PLAIN, 13));
        statusHintLabel.setForeground(TEXT_MUTED);
        statusHintLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        container.add(headerPanel);
        container.add(Box.createVerticalStrut(20));
        container.add(progressSection);
        container.add(Box.createVerticalStrut(22));
        container.add(questionCard);
        container.add(Box.createVerticalStrut(22));
        container.add(optionsGrid);
        container.add(Box.createVerticalStrut(18));
        container.add(statusHintLabel);

        rootPanel.add(container, BorderLayout.CENTER);
        rootPanel.revalidate();
        rootPanel.repaint();
    }

    private void loadQuestion() {
        if (currentQuestion >= questions.length) {
            showResult();
            return;
        }

        questionLocked = false;

        questionBadgeLabel.setText(String.format("QUESTION %02d", currentQuestion + 1));
        questionLabel.setText(
            "<html><div style='text-align:center; width:580px;'>"
            + questions[currentQuestion]
            + "</div></html>"
        );

        progressTextLabel.setText("Question " + (currentQuestion + 1) + " of " + questions.length);
        scoreValueLabel.setText(score + " / " + questions.length);
        progressBar.setProgress(currentQuestion);

        statusHintLabel.setText("Choose the best answer before time runs out");
        statusHintLabel.setForeground(TEXT_MUTED);

        for (int i = 0; i < 4; i++) {
            optionButtons[i].setOptionText(options[currentQuestion][i]);
            optionButtons[i].resetState();
            optionButtons[i].setEnabled(true);
        }

        startTimer();
    }

    private void startTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
        }

        questionStartMs = System.currentTimeMillis();
        timerRing.updateProgress(QUESTION_TIME_SEC, 1.0);

        countdownTimer = new Timer(40, e -> {
            long elapsedMs = System.currentTimeMillis() - questionStartMs;
            double remainingSec = Math.max(0.0, QUESTION_TIME_SEC - (elapsedMs / 1000.0));
            double fraction = remainingSec / QUESTION_TIME_SEC;
            int displaySec = (int) Math.ceil(remainingSec);

            timerRing.updateProgress(displaySec, fraction);

            if (remainingSec <= 0.0) {
                countdownTimer.stop();
                handleTimeout();
            }
        });
        countdownTimer.start();
    }

    private void handleTimeout() {
        if (questionLocked) {
            return;
        }
        questionLocked = true;
        timedOutCount++;

        for (int i = 0; i < 4; i++) {
            optionButtons[i].setEnabled(false);
            if (i == answers[currentQuestion]) {
                optionButtons[i].setState(OptionButton.State.CORRECT);
            } else {
                optionButtons[i].setState(OptionButton.State.DIMMED);
            }
        }

        statusHintLabel.setText("Time's up! Highlighting the correct answer...");
        statusHintLabel.setForeground(WARNING_COLOR);
        progressBar.setProgress(currentQuestion + 1);

        scheduleNextQuestion(1100);
    }

    private void checkAnswer(int selected) {
        if (questionLocked) {
            return;
        }
        questionLocked = true;

        if (countdownTimer != null) {
            countdownTimer.stop();
        }

        int correctIdx = answers[currentQuestion];
        boolean isCorrect = (selected == correctIdx);

        if (isCorrect) {
            score++;
            statusHintLabel.setText("Correct! +1 point");
            statusHintLabel.setForeground(SUCCESS_COLOR);
        } else {
            statusHintLabel.setText("Not quite — the correct answer is " + options[currentQuestion][correctIdx]);
            statusHintLabel.setForeground(ERROR_COLOR);
        }

        for (int i = 0; i < 4; i++) {
            optionButtons[i].setEnabled(false);
            if (i == correctIdx) {
                optionButtons[i].setState(OptionButton.State.CORRECT);
            } else if (i == selected) {
                optionButtons[i].setState(OptionButton.State.WRONG);
            } else {
                optionButtons[i].setState(OptionButton.State.DIMMED);
            }
        }

        scoreValueLabel.setText(score + " / " + questions.length);
        progressBar.setProgress(currentQuestion + 1);

        scheduleNextQuestion(1050);
    }

    private void scheduleNextQuestion(int delayMs) {
        if (advanceTimer != null) {
            advanceTimer.stop();
        }
        advanceTimer = new Timer(delayMs, e -> {
            currentQuestion++;
            loadQuestion();
        });
        advanceTimer.setRepeats(false);
        advanceTimer.start();
    }

    private void showResult() {
        stopTimers();
        rootPanel.removeAll();

        int total = questions.length;
        int percentage = (score * 100) / total;
        int wrongCount = total - score - timedOutCount;

        String badgeText;
        String headline;
        String subtext;
        Color tierColor;

        if (percentage >= 80) {
            badgeText = "EXCELLENT";
            headline = "Java Master!";
            subtext = "Outstanding accuracy across the challenge.";
            tierColor = SUCCESS_COLOR;
        } else if (percentage >= 60) {
            badgeText = "GOOD JOB";
            headline = "Solid Performance!";
            subtext = "You have a strong grasp of the fundamentals.";
            tierColor = ACCENT_CYAN;
        } else {
            badgeText = "KEEP GOING";
            headline = "Keep Practicing!";
            subtext = "Review the core concepts and give it another shot.";
            tierColor = WARNING_COLOR;
        }

        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(32, 42, 32, 42));

        RoundedPanel resultCard = new RoundedPanel(26, CARD_BG, CARD_BORDER);
        resultCard.setLayout(new BoxLayout(resultCard, BoxLayout.Y_AXIS));
        resultCard.setBorder(new EmptyBorder(32, 48, 32, 48));
        resultCard.setPreferredSize(new Dimension(580, 550));

        JLabel statusPill = new PillLabel(badgeText, new Color(tierColor.getRed(), tierColor.getGreen(), tierColor.getBlue(), 40), tierColor);
        statusPill.setFont(font(Font.BOLD, 12));
        statusPill.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel(headline, SwingConstants.CENTER);
        title.setFont(font(Font.BOLD, 30));
        title.setForeground(TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel(subtext, SwingConstants.CENTER);
        subtitle.setFont(font(Font.PLAIN, 14));
        subtitle.setForeground(TEXT_MUTED);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        ScoreRingPanel scoreRing = new ScoreRingPanel(percentage, score, total, tierColor);
        scoreRing.setPreferredSize(new Dimension(164, 164));
        scoreRing.setMaximumSize(new Dimension(164, 164));
        scoreRing.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Mini Stats Row
        JPanel statsRow = new JPanel(new GridLayout(1, 3, 14, 0));
        statsRow.setOpaque(false);
        statsRow.setMaximumSize(new Dimension(460, 74));

        statsRow.add(createStatCard("CORRECT", String.valueOf(score), SUCCESS_COLOR));
        statsRow.add(createStatCard("INCORRECT", String.valueOf(Math.max(0, wrongCount)), ERROR_COLOR));
        statsRow.add(createStatCard("TIMED OUT", String.valueOf(timedOutCount), WARNING_COLOR));

        // Action Buttons
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 0));
        actions.setOpaque(false);

        GradientButton playAgainBtn = new GradientButton("Play Again", ACCENT_PURPLE, ACCENT_CYAN);
        playAgainBtn.setFont(font(Font.BOLD, 15));
        playAgainBtn.setPreferredSize(new Dimension(190, 48));
        playAgainBtn.addActionListener(e -> restartQuiz());

        GhostButton exitBtn = new GhostButton("Exit");
        exitBtn.setFont(font(Font.BOLD, 14));
        exitBtn.setPreferredSize(new Dimension(110, 48));
        exitBtn.addActionListener(e -> System.exit(0));

        actions.add(playAgainBtn);
        actions.add(exitBtn);

        resultCard.add(statusPill);
        resultCard.add(Box.createVerticalStrut(12));
        resultCard.add(title);
        resultCard.add(Box.createVerticalStrut(4));
        resultCard.add(subtitle);
        resultCard.add(Box.createVerticalStrut(22));
        resultCard.add(scoreRing);
        resultCard.add(Box.createVerticalStrut(22));
        resultCard.add(statsRow);
        resultCard.add(Box.createVerticalStrut(26));
        resultCard.add(actions);

        wrapper.add(resultCard);
        rootPanel.add(wrapper, BorderLayout.CENTER);
        rootPanel.revalidate();
        rootPanel.repaint();
    }

    private JPanel createStatCard(String label, String value, Color accent) {
        RoundedPanel card = new RoundedPanel(16, new Color(36, 40, 78, 210), new Color(255, 255, 255, 18));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel valLabel = new JLabel(value, SwingConstants.CENTER);
        valLabel.setFont(font(Font.BOLD, 22));
        valLabel.setForeground(accent);
        valLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel nameLabel = new JLabel(label, SwingConstants.CENTER);
        nameLabel.setFont(font(Font.BOLD, 10));
        nameLabel.setForeground(TEXT_MUTED);
        nameLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(valLabel);
        card.add(Box.createVerticalStrut(4));
        card.add(nameLabel);
        return card;
    }

    private void restartQuiz() {
        currentQuestion = 0;
        score = 0;
        timedOutCount = 0;
        buildQuizUI();
        loadQuestion();
    }

    private void stopTimers() {
        if (countdownTimer != null) {
            countdownTimer.stop();
        }
        if (advanceTimer != null) {
            advanceTimer.stop();
        }
    }

    // ==================== Custom Aesthetic Components ====================

    private static class AmbientBackgroundPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            int w = getWidth();
            int h = getHeight();

            GradientPaint bg = new GradientPaint(0, 0, BG_TOP, w, h, BG_BOTTOM);
            g2.setPaint(bg);
            g2.fillRect(0, 0, w, h);

            // Soft ambient purple glow top-left
            RadialGradientPaint glow1 = new RadialGradientPaint(
                new Point(120, 90), 280,
                new float[]{0f, 1f},
                new Color[]{new Color(129, 98, 255, 55), new Color(129, 98, 255, 0)}
            );
            g2.setPaint(glow1);
            g2.fillOval(-160, -190, 560, 560);

            // Soft ambient cyan glow bottom-right
            RadialGradientPaint glow2 = new RadialGradientPaint(
                new Point(w - 110, h - 80), 300,
                new float[]{0f, 1f},
                new Color[]{new Color(56, 189, 248, 42), new Color(56, 189, 248, 0)}
            );
            g2.setPaint(glow2);
            g2.fillOval(w - 410, h - 380, 600, 600);

            g2.dispose();
        }
    }

    private static class RoundedPanel extends JPanel {
        private final int radius;
        private final Color fillColor;
        private final Color borderColor;

        RoundedPanel(int radius, Color fillColor, Color borderColor) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            // Subtle drop shadow
            g2.setColor(new Color(0, 0, 0, 55));
            g2.fill(new RoundRectangle2D.Double(2, 4, w - 4, h - 4, radius, radius));

            // Card surface
            g2.setColor(fillColor);
            g2.fill(new RoundRectangle2D.Double(0, 0, w - 1, h - 3, radius, radius));

            // Crisp border
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 2, h - 4, radius, radius));

            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class PillLabel extends JLabel {
        private final Color bgColor;

        PillLabel(String text, Color bgColor, Color fgColor) {
            super(text, SwingConstants.CENTER);
            this.bgColor = bgColor;
            setForeground(fgColor);
            setOpaque(false);
            setBorder(new EmptyBorder(4, 12, 4, 12));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(bgColor);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class SmoothProgressBar extends JComponent {
        private final int max;
        private int value = 0;

        SmoothProgressBar(int max) {
            this.max = Math.max(1, max);
            setOpaque(false);
        }

        void setProgress(int value) {
            this.value = Math.max(0, Math.min(max, value));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            // Track
            g2.setColor(new Color(45, 50, 88));
            g2.fillRoundRect(0, 0, w, h, h, h);

            // Fill
            int fillW = (int) Math.round((w * (double) value) / max);
            if (fillW > 0) {
                fillW = Math.max(h, fillW);
                GradientPaint gp = new GradientPaint(0, 0, ACCENT_PURPLE, w, 0, ACCENT_CYAN);
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, fillW, h, h, h);
            }

            g2.dispose();
        }
    }

    private class CircularTimerPanel extends JComponent {
        private int seconds = QUESTION_TIME_SEC;
        private double fraction = 1.0;

        void updateProgress(int seconds, double fraction) {
            this.seconds = Math.max(0, seconds);
            this.fraction = Math.max(0.0, Math.min(1.0, fraction));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight());
            int stroke = 5;
            int pad = stroke / 2 + 3;
            int arcSize = size - pad * 2;

            // Background circle
            g2.setColor(new Color(36, 40, 78, 220));
            g2.fillOval(pad, pad, arcSize, arcSize);

            // Track ring
            g2.setColor(new Color(62, 68, 112));
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(pad, pad, arcSize, arcSize);

            // Active color based on remaining time
            Color ringColor;
            if (seconds <= 4) {
                ringColor = ERROR_COLOR;
            } else if (seconds <= 8) {
                ringColor = WARNING_COLOR;
            } else {
                ringColor = ACCENT_CYAN;
            }

            g2.setColor(ringColor);
            double angle = 360.0 * fraction;
            g2.draw(new Arc2D.Double(pad, pad, arcSize, arcSize, 90, -angle, Arc2D.OPEN));

            // Center text
            String label = seconds + "s";
            g2.setFont(font(Font.BOLD, 16));
            FontMetrics fm = g2.getFontMetrics();
            int tx = (size - fm.stringWidth(label)) / 2;
            int ty = (size - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(seconds <= 4 ? ERROR_COLOR : TEXT_PRIMARY);
            g2.drawString(label, tx, ty);

            g2.dispose();
        }
    }

    private class ScoreRingPanel extends JComponent {
        private final int percentage;
        private final int scoreVal;
        private final int totalVal;
        private final Color ringColor;

        ScoreRingPanel(int percentage, int scoreVal, int totalVal, Color ringColor) {
            this.percentage = percentage;
            this.scoreVal = scoreVal;
            this.totalVal = totalVal;
            this.ringColor = ringColor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight());
            int stroke = 11;
            int pad = stroke / 2 + 4;
            int arcSize = size - pad * 2;

            // Inner circle
            g2.setColor(new Color(22, 25, 52));
            g2.fillOval(pad, pad, arcSize, arcSize);

            // Track
            g2.setColor(new Color(52, 57, 98));
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(pad, pad, arcSize, arcSize);

            // Progress arc
            g2.setColor(ringColor);
            double angle = (360.0 * percentage) / 100.0;
            g2.draw(new Arc2D.Double(pad, pad, arcSize, arcSize, 90, -angle, Arc2D.OPEN));

            // Percentage text
            String pctText = percentage + "%";
            g2.setFont(font(Font.BOLD, 34));
            FontMetrics fmPct = g2.getFontMetrics();
            int px = (size - fmPct.stringWidth(pctText)) / 2;
            int py = size / 2 + 4;
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(pctText, px, py);

            // Sub-label "X of Y"
            String sub = scoreVal + " of " + totalVal;
            g2.setFont(font(Font.BOLD, 13));
            FontMetrics fmSub = g2.getFontMetrics();
            int sx = (size - fmSub.stringWidth(sub)) / 2;
            int sy = py + 24;
            g2.setColor(TEXT_MUTED);
            g2.drawString(sub, sx, sy);

            g2.dispose();
        }
    }

    private class OptionButton extends JButton {
        enum State { DEFAULT, CORRECT, WRONG, DIMMED }

        private final String letter;
        private String optionText = "";
        private State state = State.DEFAULT;
        private boolean hovered = false;
        private boolean pressed = false;

        OptionButton(String letter) {
            this.letter = letter;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressed = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        void setOptionText(String text) {
            this.optionText = text;
            repaint();
        }

        void setState(State state) {
            this.state = state;
            repaint();
        }

        void resetState() {
            this.state = State.DEFAULT;
            this.hovered = false;
            this.pressed = false;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int arc = 16;

            Color bg;
            Color border;
            Color badgeBg;
            Color badgeFg;
            Color textColor = TEXT_PRIMARY;

            switch (state) {
                case CORRECT:
                    bg = SUCCESS_BG;
                    border = SUCCESS_COLOR;
                    badgeBg = SUCCESS_COLOR;
                    badgeFg = Color.WHITE;
                    break;
                case WRONG:
                    bg = ERROR_BG;
                    border = ERROR_COLOR;
                    badgeBg = ERROR_COLOR;
                    badgeFg = Color.WHITE;
                    break;
                case DIMMED:
                    bg = new Color(32, 35, 66, 150);
                    border = new Color(255, 255, 255, 14);
                    badgeBg = new Color(52, 56, 98, 140);
                    badgeFg = TEXT_MUTED;
                    textColor = new Color(165, 173, 205, 140);
                    break;
                default:
                    if (pressed && isEnabled()) {
                        bg = new Color(64, 70, 124);
                        border = ACCENT_CYAN;
                    } else if (hovered && isEnabled()) {
                        bg = SURFACE_HOVER;
                        border = ACCENT_PURPLE;
                    } else {
                        bg = SURFACE_SOFT;
                        border = new Color(255, 255, 255, 28);
                    }
                    badgeBg = hovered && isEnabled() ? ACCENT_PURPLE : new Color(60, 66, 114);
                    badgeFg = TEXT_PRIMARY;
                    break;
            }

            // Button background
            g2.setColor(bg);
            g2.fillRoundRect(1, 1, w - 2, h - 2, arc, arc);

            // Button border
            g2.setColor(border);
            g2.setStroke(new BasicStroke(state == State.DEFAULT && !hovered ? 1.1f : 1.7f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, arc, arc);

            // Left letter badge
            int badgeSize = 34;
            int badgeX = 16;
            int badgeY = (h - badgeSize) / 2;
            g2.setColor(badgeBg);
            g2.fillRoundRect(badgeX, badgeY, badgeSize, badgeSize, 10, 10);

            g2.setFont(font(Font.BOLD, 14));
            FontMetrics fmBadge = g2.getFontMetrics();
            int lx = badgeX + (badgeSize - fmBadge.stringWidth(letter)) / 2;
            int ly = badgeY + (badgeSize - fmBadge.getHeight()) / 2 + fmBadge.getAscent();
            g2.setColor(badgeFg);
            g2.drawString(letter, lx, ly);

            // Option label
            g2.setFont(getFont());
            FontMetrics fmText = g2.getFontMetrics();
            int tx = badgeX + badgeSize + 14;
            int ty = (h - fmText.getHeight()) / 2 + fmText.getAscent();
            g2.setColor(textColor);
            g2.drawString(optionText, tx, ty);

            // Draw crisp vector checkmark / cross icon on right when answered
            if (state == State.CORRECT) {
                drawCheckIcon(g2, w - 28, h / 2, SUCCESS_COLOR);
            } else if (state == State.WRONG) {
                drawCrossIcon(g2, w - 28, h / 2, ERROR_COLOR);
            }

            g2.dispose();
        }

        private void drawCheckIcon(Graphics2D g2, int cx, int cy, Color color) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - 6, cy, cx - 1, cy + 5);
            g2.drawLine(cx - 1, cy + 5, cx + 7, cy - 5);
        }

        private void drawCrossIcon(Graphics2D g2, int cx, int cy, Color color) {
            g2.setColor(color);
            g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(cx - 5, cy - 5, cx + 5, cy + 5);
            g2.drawLine(cx + 5, cy - 5, cx - 5, cy + 5);
        }
    }

    private static class GradientButton extends JButton {
        private final Color c1;
        private final Color c2;
        private boolean hovered = false;

        GradientButton(String text, Color c1, Color c2) {
            super(text);
            this.c1 = c1;
            this.c2 = c2;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(Color.WHITE);
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            Color start = hovered ? c1.brighter() : c1;
            Color end = hovered ? c2.brighter() : c2;

            GradientPaint gp = new GradientPaint(0, 0, start, w, h, end);
            g2.setPaint(gp);
            g2.fillRoundRect(0, 0, w, h, 14, 14);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class GhostButton extends JButton {
        private boolean hovered = false;

        GhostButton(String text) {
            super(text);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setForeground(TEXT_MUTED);
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    setForeground(TEXT_PRIMARY);
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    setForeground(TEXT_MUTED);
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            g2.setColor(hovered ? new Color(255, 255, 255, 22) : new Color(255, 255, 255, 10));
            g2.fillRoundRect(0, 0, w, h, 14, 14);

            g2.setColor(new Color(255, 255, 255, 38));
            g2.setStroke(new BasicStroke(1.2f));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 14, 14);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(QuizGame::new);
    }
}
