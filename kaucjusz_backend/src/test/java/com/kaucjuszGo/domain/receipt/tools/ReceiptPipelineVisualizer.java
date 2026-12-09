package com.kaucjuszGo.domain.receipt.tools;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

import com.kaucjuszGo.domain.receipt.ReceiptAiAnalyzer;
import com.kaucjuszGo.domain.receipt.ReceiptAiAnalyzer.ReceiptAnalysisResult;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper.AlignedBarcodeCrop;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper.PreparedOcrRegion;
import com.kaucjuszGo.domain.receipt.ocr.OcrAmountParser;
import com.kaucjuszGo.domain.receipt.ocr.TesseractCliOcrEngine;
import com.kaucjuszGo.domain.receipt.parser.*;
import com.kaucjuszGo.domain.receipt.reader.BarcodeAndOcrReceiptReader;
import com.kaucjuszGo.domain.receipt.reader.BarcodeBounds;
import com.kaucjuszGo.domain.receipt.reader.BarcodeOnlyReceiptReader;
import com.kaucjuszGo.domain.receipt.rule.*;

/**
 * Lokalne narzedzie podgladu calego potoku AI (ZXing -> OCR Crop -> Tesseract -> Parser -> Reguly -> Dual-Hash).
 * Uruchamiane recznie: przekaz sciezke do folderu ze zdjeciami paragonow jako argument programu.
 */
public class ReceiptPipelineVisualizer extends JFrame {

    private final List<Path> photoPaths;
    private final ReceiptAiAnalyzer analyzer;
    private final AmountRegionCropper cropper;
    private final Map<Integer, PhotoStageData> cache = new HashMap<>();
    private int currentIndex = 0;

    private final JLabel counterLabel = new JLabel();
    private final JComboBox<String> fileSelector = new JComboBox<>();
    private final JButton prevBtn = new JButton("<< Poprzedni");
    private final JButton nextBtn = new JButton("Nastepny >>");
    private final JCheckBox onlyDecodedCheck = new JCheckBox("Tylko z odczytanym kodem");

    private final ImagePanel originalPanel = new ImagePanel();
    private final ImagePanel alignedPanel = new ImagePanel();
    private final ImagePanel rawCropPanel = new ImagePanel();
    private final ImagePanel preparedCropPanel = new ImagePanel();
    private final JLabel cropTransformLabel = new JLabel(" ");

    private final JLabel statusBadge = new JLabel("...", SwingConstants.CENTER);
    private final JTextArea detailsArea = new JTextArea();

    private record PhotoStageData(
            String fileName,
            BufferedImage original,
            BufferedImage alignedWithBoxes,
            BufferedImage rawCrop,
            PreparedOcrRegion preparedCrop,
            double appliedDeskewDegrees,
            ReceiptAnalysisResult result
    ) {}

    public ReceiptPipelineVisualizer(List<Path> photoPaths) {
        super("KaucjuszGo — Wizualizacja Pipeline'u V2 (ZXing -> OCR Crop -> Tesseract -> Parser -> Reguly)");
        this.photoPaths = photoPaths;

        ReceiptScannerProperties props = new ReceiptScannerProperties();
        OcrAmountParser ocrAmountParser = new OcrAmountParser();
        this.cropper = new AmountRegionCropper();

        BarcodeAndOcrReceiptReader reader = new BarcodeAndOcrReceiptReader(
                new BarcodeOnlyReceiptReader(),
                this.cropper,
                new TesseractCliOcrEngine(props, ocrAmountParser),
                ocrAmountParser,
                props
        );

        this.analyzer = new ReceiptAiAnalyzer(
                reader,
                List.of(
                        new LidlReceiptParser(),
                        new BiedronkaReceiptParser(),
                        new DinoStokrotkaReceiptParser(),
                        new LewiatanReceiptParser(),
                        new KauflandReceiptParser(),
                        new FallbackReceiptParser()
                ),
                List.of(
                        new HighAmountRule(props),
                        new AmountStepRule(props),
                        new OcrAmountMatchRule(props)
                ),
                new ReceiptHasher(),
                props
        );

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1420, 860);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(new Color(242, 244, 248));

        add(buildTopBar(), BorderLayout.NORTH);
        add(buildCenterPipeline(), BorderLayout.CENTER);

        setupEvents();
        loadPhotoAsync(0);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(new Color(24, 32, 48));
        bar.setBorder(new EmptyBorder(10, 16, 10, 16));

        JLabel title = new JLabel("KaucjuszGo AI Pipeline V2");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 17));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        controls.setOpaque(false);

        styleButton(prevBtn);
        styleButton(nextBtn);

        for (int i = 0; i < photoPaths.size(); i++) {
            fileSelector.addItem((i + 1) + ". " + photoPaths.get(i).getFileName());
        }
        fileSelector.setPreferredSize(new Dimension(280, 30));

        counterLabel.setForeground(new Color(200, 212, 230));
        counterLabel.setFont(new Font("SansSerif", Font.BOLD, 13));

        onlyDecodedCheck.setOpaque(false);
        onlyDecodedCheck.setForeground(new Color(210, 220, 235));
        onlyDecodedCheck.setFocusable(false);

        controls.add(prevBtn);
        controls.add(fileSelector);
        controls.add(nextBtn);
        controls.add(counterLabel);
        controls.add(onlyDecodedCheck);

        JLabel hint = new JLabel("Strzalki <- / -> zmieniaja paragon");
        hint.setForeground(new Color(150, 165, 190));
        hint.setFont(new Font("SansSerif", Font.PLAIN, 12));

        bar.add(title, BorderLayout.WEST);
        bar.add(controls, BorderLayout.CENTER);
        bar.add(hint, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildCenterPipeline() {
        JPanel main = new JPanel(new GridLayout(1, 3, 14, 0));
        main.setOpaque(false);
        main.setBorder(new EmptyBorder(8, 14, 14, 14));

        main.add(wrapCard("1. ORYGINALNY PARAGON (wejscie z telefonu)", originalPanel));

        JPanel middle = new JPanel(new GridBagLayout());
        middle.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;

        gbc.gridy = 0;
        gbc.weighty = 0.56;
        gbc.insets = new Insets(0, 0, 8, 0);
        middle.add(wrapCard("2. ZXING: WYPROSTOWANY + RAMKI (zielony=kod, niebieski=OCR)", alignedPanel), gbc);

        JPanel ocrSteps = new JPanel();
        ocrSteps.setLayout(new BoxLayout(ocrSteps, BoxLayout.Y_AXIS));
        ocrSteps.setBackground(Color.WHITE);
        ocrSteps.setBorder(new EmptyBorder(6, 8, 6, 8));

        JLabel rawLbl = new JLabel("A) Surowy wycinek znad kodu kreskowego:");
        rawLbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        rawLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        rawCropPanel.setPreferredSize(new Dimension(380, 95));
        rawCropPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        cropTransformLabel.setFont(new Font("SansSerif", Font.BOLD, 12));
        cropTransformLabel.setForeground(new Color(25, 95, 180));
        cropTransformLabel.setBorder(new EmptyBorder(6, 0, 4, 0));
        cropTransformLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        preparedCropPanel.setPreferredSize(new Dimension(380, 95));
        preparedCropPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        ocrSteps.add(rawLbl);
        ocrSteps.add(Box.createVerticalStrut(4));
        ocrSteps.add(rawCropPanel);
        ocrSteps.add(cropTransformLabel);
        ocrSteps.add(preparedCropPanel);

        gbc.gridy = 1;
        gbc.weighty = 0.44;
        gbc.insets = new Insets(0, 0, 0, 0);
        middle.add(wrapCard("3. WYCINEK POD OCR (AmountRegionCropper)", ocrSteps), gbc);

        main.add(middle);

        JPanel rightContent = new JPanel(new BorderLayout(0, 10));
        rightContent.setBackground(Color.WHITE);
        rightContent.setBorder(new EmptyBorder(10, 10, 10, 10));

        statusBadge.setOpaque(true);
        statusBadge.setFont(new Font("SansSerif", Font.BOLD, 20));
        statusBadge.setForeground(Color.WHITE);
        statusBadge.setBorder(new EmptyBorder(12, 10, 12, 10));

        detailsArea.setEditable(false);
        detailsArea.setFont(new Font("Consolas", Font.PLAIN, 13));
        detailsArea.setBackground(new Color(248, 250, 253));
        detailsArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        detailsArea.setLineWrap(true);
        detailsArea.setWrapStyleWord(true);

        rightContent.add(statusBadge, BorderLayout.NORTH);
        rightContent.add(new JScrollPane(detailsArea), BorderLayout.CENTER);

        main.add(wrapCard("4. WYNIK ANALIZY (ZXing + Tesseract OCR + Parser + Reguly)", rightContent));
        return main;
    }

    private JPanel wrapCard(String headerText, JComponent content) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(Color.WHITE);
        card.setBorder(new LineBorder(new Color(210, 216, 226), 1, true));

        JLabel header = new JLabel(headerText);
        header.setOpaque(true);
        header.setBackground(new Color(235, 240, 248));
        header.setForeground(new Color(30, 42, 62));
        header.setFont(new Font("SansSerif", Font.BOLD, 12));
        header.setBorder(new EmptyBorder(8, 10, 8, 10));

        card.add(header, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private void styleButton(JButton btn) {
        btn.setFocusable(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBackground(new Color(48, 118, 210));
        btn.setForeground(Color.WHITE);
        btn.setBorder(new EmptyBorder(6, 12, 6, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void setupEvents() {
        prevBtn.addActionListener(e -> navigate(-1));
        nextBtn.addActionListener(e -> navigate(1));
        fileSelector.addActionListener(e -> {
            int idx = fileSelector.getSelectedIndex();
            if (idx >= 0 && idx != currentIndex) {
                loadPhotoAsync(idx);
            }
        });

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(ev -> {
            if (ev.getID() == KeyEvent.KEY_PRESSED) {
                if (ev.getKeyCode() == KeyEvent.VK_RIGHT) {
                    navigate(1);
                    return true;
                } else if (ev.getKeyCode() == KeyEvent.VK_LEFT) {
                    navigate(-1);
                    return true;
                }
            }
            return false;
        });
    }

    private void navigate(int delta) {
        if (photoPaths.isEmpty()) return;
        int target = (currentIndex + delta + photoPaths.size()) % photoPaths.size();
        if (!onlyDecodedCheck.isSelected()) {
            loadPhotoAsync(target);
            return;
        }
        int attempts = 0;
        int candidate = target;
        while (attempts < photoPaths.size()) {
            PhotoStageData data = analyzeSync(candidate);
            if (data.result().extraction().hasBarcode()) {
                loadPhotoAsync(candidate);
                return;
            }
            candidate = (candidate + delta + photoPaths.size()) % photoPaths.size();
            attempts++;
        }
        loadPhotoAsync(target);
    }

    private void loadPhotoAsync(int index) {
        currentIndex = index;
        if (fileSelector.getSelectedIndex() != index) {
            fileSelector.setSelectedIndex(index);
        }
        counterLabel.setText((index + 1) + " / " + photoPaths.size());

        if (cache.containsKey(index)) {
            renderData(cache.get(index));
            return;
        }

        statusBadge.setBackground(new Color(100, 115, 135));
        statusBadge.setText("ANALIZUJE ZDJECIE...");
        detailsArea.setText("Trwa dekodowanie ZXing, wycinanie strefy i odczyt Tesseract OCR...");

        SwingWorker<PhotoStageData, Void> worker = new SwingWorker<>() {
            @Override
            protected PhotoStageData doInBackground() {
                return analyzeSync(index);
            }

            @Override
            protected void done() {
                try {
                    PhotoStageData data = get();
                    if (currentIndex == index) {
                        renderData(data);
                    }
                } catch (Exception ex) {
                    detailsArea.setText("Blad analizy: " + ex.getMessage());
                }
            }
        };
        worker.execute();
    }

    private synchronized PhotoStageData analyzeSync(int index) {
        if (cache.containsKey(index)) {
            return cache.get(index);
        }
        Path path = photoPaths.get(index);
        try {
            byte[] bytes = Files.readAllBytes(path);
            BufferedImage original = ImageIO.read(new ByteArrayInputStream(bytes));
            ReceiptAnalysisResult result = analyzer.analyze(new ByteArrayInputStream(bytes));

            BarcodeBounds bounds = result.extraction().barcodeBounds();
            BufferedImage alignedWithBoxes = null;
            BufferedImage rawCrop = null;
            PreparedOcrRegion prepared = null;
            double appliedDeskew = 0.0;

            if (original != null && bounds != null && bounds.width() > 0) {
                AlignedBarcodeCrop alignedCrop = cropper.locateAndCropAboveBarcode(original, bounds);
                if (alignedCrop != null) {
                    rawCrop = alignedCrop.rawCrop();
                    prepared = cropper.prepareRegionForOcr(rawCrop);
                    alignedWithBoxes = drawOverlayBoxes(alignedCrop);
                    appliedDeskew = alignedCrop.appliedDeskewDegrees();
                }
            }

            PhotoStageData data = new PhotoStageData(
                    path.getFileName().toString(),
                    original,
                    alignedWithBoxes,
                    rawCrop,
                    prepared,
                    appliedDeskew,
                    result
            );
            cache.put(index, data);
            return data;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void renderData(PhotoStageData data) {
        originalPanel.setImage(data.original(), "Brak obrazu");
        alignedPanel.setImage(
                data.alignedWithBoxes(),
                "ZXing nie wykryl kodu kreskowego na tym zdjeciu"
        );
        rawCropPanel.setImage(data.rawCrop(), "Brak wycinka (brak kodu kreskowego)");

        if (data.preparedCrop() != null) {
            preparedCropPanel.setImage(data.preparedCrop().image(), "");
            String mode = data.preparedCrop().invertedBannerDetected()
                    ? "B) CIEMNY BANER -> NEGATYW + OTSU + USUWANIE RAMEK (BFS):"
                    : "B) JASNE TLO (np. Lewiatan) -> OTSU + USUWANIE RAMEK (BFS):";
            cropTransformLabel.setText(mode);
        } else {
            preparedCropPanel.setImage(null, "Brak wycinka OCR");
            cropTransformLabel.setText("B) Brak przygotowanego wycinka OCR:");
        }

        var pr = data.result().parsedReceipt();
        var ext = data.result().extraction();
        var h = data.result().hashes();

        statusBadge.setText(pr.status().name() + "  |  " + pr.operator().name());
        statusBadge.setBackground(switch (pr.status()) {
            case ZAAKCEPTOWANY -> new Color(34, 139, 74);
            case DO_WERYFIKACJI -> new Color(214, 128, 22);
            case ODRZUCONY -> new Color(196, 48, 48);
        });

        StringBuilder sb = new StringBuilder();
        sb.append("PLIK: ").append(data.fileName()).append("\n");
        sb.append("========================================\n\n");

        sb.append("[1] ODCZYT ZXING\n");
        sb.append("  Kod:    ").append(ext.hasBarcode() ? ext.rawBarcode() : "(nie odczytano)").append("\n");
        sb.append("  Format: ").append(ext.barcodeFormat() != null ? ext.barcodeFormat() : "-").append("\n");
        if (ext.barcodeBounds() != null) {
            sb.append("  Obrot:  ").append(ext.barcodeBounds().rotationDegrees()).append(" deg");
            if (Math.abs(data.appliedDeskewDegrees()) >= 0.1) {
                sb.append(String.format(Locale.US, " (deskew %+.1f deg)", data.appliedDeskewDegrees()));
            }
            if (ext.barcodeBounds().upsideDown()) sb.append(" (do gory nogami)");
            sb.append("\n");
        }
        sb.append("\n");

        sb.append("[2] TESSERACT OCR PASKA KWOTY (V2)\n");
        sb.append("  Surowy tekst: ").append(ext.rawOcrText() != null ? "\"" + ext.rawOcrText() + "\"" : "(brak)").append("\n");
        sb.append("  Kwota z OCR:  ").append(formatGrosze(ext.ocrAmountGrosze())).append("\n\n");

        sb.append("[3] PARSER SIECI (Strategy)\n");
        sb.append("  Siec:       ").append(pr.operator()).append("\n");
        sb.append("  Kaucja:     ").append(formatGrosze(pr.depositAmountGrosze())).append("\n");
        sb.append("  Bez kaucji: ").append(formatGrosze(pr.nonDepositAmountGrosze())).append("\n");
        sb.append("  RAZEM:      ").append(formatGrosze(pr.totalAmountGrosze())).append("\n\n");

        sb.append("[4] REGULY WALIDACJI (ReceiptRule)\n");
        for (ReceiptRuleResult r : data.result().ruleResults()) {
            if (r.passed()) {
                sb.append("  [OK]    ").append(r.ruleName()).append("\n");
            } else {
                sb.append("  [FLAGA] ").append(r.ruleName())
                  .append(" -> ").append(r.reasonCode()).append("\n")
                  .append("          ").append(r.details()).append("\n");
            }
        }
        sb.append("\n");

        sb.append("[5] DUAL-HASH (SHA-256 anty-duplikat)\n");
        sb.append("  barcode_hash:\n    ").append(shortHash(h.barcodeHash())).append("\n");
        sb.append("  receipt_fingerprint:\n    ").append(shortHash(h.receiptFingerprintHash())).append("\n");

        detailsArea.setText(sb.toString());
        detailsArea.setCaretPosition(0);
    }

    private static BufferedImage drawOverlayBoxes(AlignedBarcodeCrop crop) {
        BufferedImage aligned = crop.alignedImage();
        BufferedImage copy = new BufferedImage(aligned.getWidth(), aligned.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(aligned, 0, 0, null);

        int bw = Math.max(10, crop.barcodeMaxX() - crop.barcodeMinX());
        g.setColor(new Color(0, 200, 80));
        g.setStroke(new BasicStroke(Math.max(3f, bw / 110f)));
        int barcodeEstH = (int) Math.round(bw * 0.22);
        g.drawRect(
                crop.barcodeMinX(),
                crop.barcodeTopY(),
                bw,
                Math.min(barcodeEstH, aligned.getHeight() - crop.barcodeTopY() - 1)
        );

        g.setColor(new Color(30, 120, 255));
        g.drawRect(crop.cropX(), crop.cropY(), crop.cropWidth(), crop.cropHeight());

        g.dispose();
        return copy;
    }

    private static String formatGrosze(Integer grosze) {
        if (grosze == null) return "-";
        return String.format(Locale.forLanguageTag("pl-PL"), "%.2f zl (%d gr)", grosze / 100.0, grosze);
    }

    private static String shortHash(String hash) {
        if (hash == null) return "(brak)";
        return hash.substring(0, 32) + "...";
    }

    private static class ImagePanel extends JPanel {
        private BufferedImage image;
        private String emptyText = "";

        public ImagePanel() {
            setBackground(new Color(248, 250, 253));
        }

        public void setImage(BufferedImage image, String emptyText) {
            this.image = image;
            this.emptyText = emptyText;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            if (image == null) {
                g2.setColor(new Color(130, 140, 155));
                g2.setFont(new Font("SansSerif", Font.ITALIC, 13));
                FontMetrics fm = g2.getFontMetrics();
                int x = Math.max(10, (getWidth() - fm.stringWidth(emptyText)) / 2);
                int y = getHeight() / 2;
                g2.drawString(emptyText, x, y);
                return;
            }

            int pad = 8;
            int availW = Math.max(1, getWidth() - 2 * pad);
            int availH = Math.max(1, getHeight() - 2 * pad);
            double scale = Math.min((double) availW / image.getWidth(), (double) availH / image.getHeight());
            int drawW = (int) Math.round(image.getWidth() * scale);
            int drawH = (int) Math.round(image.getHeight() * scale);
            int x = (getWidth() - drawW) / 2;
            int y = (getHeight() - drawH) / 2;
            g2.drawImage(image, x, y, drawW, drawH, null);
        }
    }

    public static void main(String[] args) throws Exception {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());

        Path folder;
        if (args.length > 0 && !args[0].isBlank()) {
            folder = Path.of(args[0]);
        } else {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Wybierz folder ze zdjeciami paragonow");
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            folder = chooser.getSelectedFile().toPath();
        }

        List<Path> photos;
        try (var stream = Files.list(folder)) {
            photos = stream
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png");
                    })
                    .sorted()
                    .toList();
        }
        if (photos.isEmpty()) {
            System.err.println("Brak zdjec (.jpg/.png) w folderze: " + folder);
            return;
        }
        SwingUtilities.invokeLater(() -> new ReceiptPipelineVisualizer(photos).setVisible(true));
    }
}
