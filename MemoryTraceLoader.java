import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.io.*;
import java.util.*;

public class MemoryTraceLoader extends JFrame {

    private static final int PAGE_SIZE = 4096;           // 4KB
    private static final int MAX_MEMORY_PAGES = 256;     // Páginas simuladas

    private final boolean[] pageLoaded;
    private final boolean[] pageDirty;
    private final int[] pageUsage;

    private JPanel memoryPanel;
    private JLabel statusLabel;
    private JProgressBar progressBar;
    private int totalProcessed = 0;
    
    // Variables para el layout dinámico
    private int cols = 16;  // Columnas fijas
    private int rows = 16;  // Filas calculadas: 256/16 = 16
    private int cellSize = 30;  // Tamaño de cada celda
    private int gap = 8;    // Espacio entre celdas

    public MemoryTraceLoader() {
        pageLoaded = new boolean[MAX_MEMORY_PAGES];
        pageDirty = new boolean[MAX_MEMORY_PAGES];
        pageUsage = new int[MAX_MEMORY_PAGES];

        // Calcular tamaño del panel de memoria
        int panelWidth = cols * (cellSize + gap) + gap * 2 + 40;  // +40 para márgenes
        int panelHeight = rows * (cellSize + gap) + gap * 2 + 40;
        
        // Configuración de la ventana principal
        setTitle("Mapa de Memoria - Cargador de Trazas");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        
        // Panel superior con botones
        JPanel topPanel = createTopPanel();
        add(topPanel, BorderLayout.NORTH);

        // Panel de memoria con scroll - tamaño calculado dinámicamente
        memoryPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawMemoryMap(g);
            }
            
            @Override
            public Dimension getPreferredSize() {
                // Tamaño preferido basado en el cálculo de celdas
                return new Dimension(panelWidth, panelHeight);
            }
        };
        memoryPanel.setBackground(Color.WHITE);
        memoryPanel.setLayout(null); // Usamos layout null para posicionamiento absoluto
        
        JScrollPane scrollPane = new JScrollPane(memoryPanel);
        scrollPane.setBorder(new TitledBorder(
            new LineBorder(Color.GRAY, 1),
            "Visualización de Páginas de Memoria",
            TitledBorder.CENTER,
            TitledBorder.TOP,
            new Font("Segoe UI", Font.BOLD, 12),
            new Color(70, 70, 70)
        ));
        scrollPane.getViewport().setBackground(Color.WHITE);
        
        add(scrollPane, BorderLayout.CENTER);

        // Panel inferior con información
        JPanel bottomPanel = createBottomPanel();
        add(bottomPanel, BorderLayout.SOUTH);
        
        // Establecer colores y tema
        getContentPane().setBackground(new Color(240, 240, 245));
        
        // Ajustar tamaño de la ventana automáticamente
        pack();
        
        // Centrar ventana después de pack()
        setLocationRelativeTo(null);
        
        // Añadir un poco más de tamaño para que se vea mejor
        setSize(getWidth() + 20, getHeight() + 20);
    }

    private JPanel createTopPanel() {
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 15));
        topPanel.setBackground(new Color(50, 100, 150));
        topPanel.setBorder(new EmptyBorder(15, 10, 15, 10));

        // Botón para bzip
        JButton loadBzipBtn = createStyledButton("Cargar bzip.trace", new Color(255, 140, 0));
        loadBzipBtn.setForeground(Color.BLACK);
        loadBzipBtn.addActionListener(e -> loadTrace(
            "C:\\Users\\Julian Bendaña\\Documents\\Sistemas Operativos 2\\Cargador de Strings\\bzip\\bzip.trace"
        ));

        // Botón para gcc
        JButton loadGccBtn = createStyledButton("Cargar gcc.trace", new Color(60, 179, 113));
        loadGccBtn.setForeground(Color.BLACK);
        loadGccBtn.addActionListener(e -> loadTrace(
            "C:\\Users\\Julian Bendaña\\Documents\\Sistemas Operativos 2\\Cargador de Strings\\gcc\\gcc.trace"
        ));

        topPanel.add(loadBzipBtn);
        topPanel.add(loadGccBtn);

        return topPanel;
    }

    private JButton createStyledButton(String text, Color color) {
        JButton button = new JButton(text);
        button.setFont(new Font("Segoe UI", Font.BOLD, 14));
        button.setBackground(color);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setBorder(new CompoundBorder(
            new LineBorder(color.darker(), 1),
            new EmptyBorder(10, 25, 10, 25)
        ));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        // Efecto hover
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                button.setBackground(color.brighter());
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                button.setBackground(color);
            }
        });
        
        return button;
    }

    private JPanel createBottomPanel() {
        JPanel bottomPanel = new JPanel(new BorderLayout(10, 10));
        bottomPanel.setBackground(new Color(240, 240, 245));
        bottomPanel.setBorder(new EmptyBorder(10, 15, 15, 15));

        // Barra de progreso
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        progressBar.setForeground(new Color(70, 130, 180));
        progressBar.setBackground(new Color(220, 220, 220));
        progressBar.setBorder(new LineBorder(Color.GRAY, 1));
        progressBar.setVisible(false);

        // Etiqueta de estado
        statusLabel = new JLabel("Esperando carga de archivo...", SwingConstants.CENTER);
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(70, 70, 70));

        // Panel de leyenda
        JPanel legendPanel = createLegendPanel();

        bottomPanel.add(statusLabel, BorderLayout.NORTH);
        bottomPanel.add(progressBar, BorderLayout.CENTER);
        bottomPanel.add(legendPanel, BorderLayout.SOUTH);

        return bottomPanel;
    }

    private JPanel createLegendPanel() {
        JPanel legendPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
        legendPanel.setBackground(new Color(240, 240, 245));

        legendPanel.add(createLegendItem(Color.LIGHT_GRAY, "Página Libre"));
        legendPanel.add(createLegendItem(Color.BLUE, "Página Limpia"));
        legendPanel.add(createLegendItem(Color.RED, "Página Sucia (Modificada)"));
        
        JLabel totalLabel = new JLabel("Total Procesado: 0");
        totalLabel.setFont(new Font("Segoe UI", Font.BOLD, 11));
        totalLabel.setForeground(Color.BLACK);
        legendPanel.add(totalLabel);

        return legendPanel;
    }

    private JPanel createLegendItem(Color color, String text) {
        JPanel itemPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        itemPanel.setBackground(new Color(240, 240, 245));

        JPanel colorBox = new JPanel();
        colorBox.setPreferredSize(new Dimension(15, 15));
        colorBox.setBackground(color);
        colorBox.setBorder(new LineBorder(Color.DARK_GRAY, 1));

        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 11));

        itemPanel.add(colorBox);
        itemPanel.add(label);

        return itemPanel;
    }

    private void loadTrace(String path) {
        // Resetear datos
        Arrays.fill(pageLoaded, false);
        Arrays.fill(pageDirty, false);
        Arrays.fill(pageUsage, 0);
        totalProcessed = 0;

        // Configurar barra de progreso
        progressBar.setValue(0);
        progressBar.setVisible(true);
        statusLabel.setText("Cargando archivo: " + new File(path).getName());
        
        // Usar SwingWorker para no bloquear la interfaz
        SwingWorker<Void, Integer> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                try (BufferedReader br = new BufferedReader(new FileReader(path))) {
                    String line;
                    int processed = 0;

                    while ((line = br.readLine()) != null && processed < 1_000_000) {
                        line = line.trim();
                        if (line.isEmpty()) continue;

                        String[] parts = line.split("\\s+");
                        if (parts.length < 2) continue;

                        long address = Long.parseLong(parts[0], 16);
                        char op = parts[1].charAt(0);

                        int page = (int) (address / PAGE_SIZE) % MAX_MEMORY_PAGES;

                        pageLoaded[page] = true;
                        pageUsage[page]++;

                        if (op == 'W') {
                            pageDirty[page] = true;
                        }

                        processed++;
                        totalProcessed = processed;

                        // Actualizar progreso cada 1000 líneas
                        if (processed % 1000 == 0) {
                            publish(processed);
                        }
                    }
                    
                    publish(processed); // Última actualización
                    
                } catch (Exception ex) {
                    ex.printStackTrace();
                    throw ex;
                }
                return null;
            }

            @Override
            protected void process(java.util.List<Integer> chunks) {
                int lastProcessed = chunks.get(chunks.size() - 1);
                int progress = (int) ((lastProcessed / 1_000_000.0) * 100);
                progressBar.setValue(Math.min(progress, 100));
                progressBar.setString(lastProcessed + " / 1,000,000 referencias");
                
                // Actualizar leyenda
                updateLegend(lastProcessed);
                
                repaint();
            }

            @Override
            protected void done() {
                progressBar.setVisible(false);
                try {
                    get();
                    statusLabel.setText("¡Carga completa! Archivo procesado correctamente.");
                    JOptionPane.showMessageDialog(MemoryTraceLoader.this,
                        "Carga completada exitosamente.\nTotal de referencias procesadas: " + 
                        String.format("%,d", totalProcessed),
                        "Información",
                        JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    ex.printStackTrace();
                    statusLabel.setText("Error al cargar el archivo.");
                    JOptionPane.showMessageDialog(MemoryTraceLoader.this,
                        "Error al leer el archivo: " + ex.getMessage(),
                        "Error",
                        JOptionPane.ERROR_MESSAGE);
                }
            }
        };

        worker.execute();
    }
    
    private void updateLegend(int processedCount) {
        // Buscar y actualizar la etiqueta de total procesado
        Component bottomPanel = ((BorderLayout)getContentPane().getLayout()).getLayoutComponent(BorderLayout.SOUTH);
        if (bottomPanel instanceof JPanel) {
            Component[] comps = ((JPanel)bottomPanel).getComponents();
            for (Component comp : comps) {
                if (comp instanceof JPanel) {
                    Component[] subComps = ((JPanel)comp).getComponents();
                    for (Component subComp : subComps) {
                        if (subComp instanceof JLabel) {
                            JLabel label = (JLabel) subComp;
                            if (label.getText().contains("Total Procesado")) {
                                label.setText("Total Procesado: " + String.format("%,d", processedCount));
                            }
                        }
                    }
                }
            }
        }
    }

    private void drawMemoryMap(Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Calcular posición centrada
        int totalGridWidth = cols * (cellSize + gap) - gap;
        int totalGridHeight = rows * (cellSize + gap) - gap;
        
        int startX = (memoryPanel.getWidth() - totalGridWidth) / 2;
        int startY = (memoryPanel.getHeight() - totalGridHeight) / 2;
        
        // Asegurar que startX y startY no sean negativos
        startX = Math.max(startX, gap);
        startY = Math.max(startY, gap);

        for (int i = 0; i < MAX_MEMORY_PAGES; i++) {
            int row = i / cols;
            int col = i % cols;

            int x = startX + col * (cellSize + gap);
            int y = startY + row * (cellSize + gap);

            // Determinar color
            Color fillColor;
            if (!pageLoaded[i]) {
                fillColor = Color.LIGHT_GRAY;   // Libre
            } else if (pageDirty[i]) {
                fillColor = new Color(220, 60, 60);  // Rojo más suave
            } else {
                fillColor = new Color(60, 120, 200); // Azul más atractivo
            }

            // Dibujar cuadro con borde
            g2d.setColor(fillColor);
            g2d.fillRoundRect(x, y, cellSize, cellSize, 6, 6);
            
            // Borde más oscuro para mejor visibilidad
            g2d.setColor(fillColor.darker().darker());
            g2d.setStroke(new BasicStroke(1.2f));
            g2d.drawRoundRect(x, y, cellSize, cellSize, 6, 6);

            // Mostrar número de página
            g2d.setColor(Color.BLACK);
            g2d.setFont(new Font("Segoe UI", Font.PLAIN, 9));
            
            String pageNum = String.valueOf(i);
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(pageNum);
            int textHeight = fm.getAscent();
            
            g2d.drawString(pageNum, 
                x + (cellSize - textWidth) / 2, 
                y + (cellSize + textHeight) / 2 - 3);

            // Mostrar conteo de uso si la página está cargada y tiene más de 1 acceso
            // SIN el círculo de fondo
            if (pageLoaded[i] && pageUsage[i] > 1) {
                g2d.setColor(Color.WHITE);
                g2d.setFont(new Font("Segoe UI", Font.BOLD, 8));
                
                String usage = String.valueOf(pageUsage[i]);
                int usageWidth = g2d.getFontMetrics().stringWidth(usage);
                
                // Solo dibujar el número, sin círculo
                g2d.drawString(usage, 
                    x + cellSize - usageWidth - 4, 
                    y + cellSize - 4);
            }
        }
        
        // Dibujar grid lines para mejor visualización
        g2d.setColor(new Color(200, 200, 200, 50));
        g2d.setStroke(new BasicStroke(0.5f));
        
        // Líneas verticales
        for (int col = 0; col <= cols; col++) {
            int x = startX + col * (cellSize + gap) - gap/2;
            g2d.drawLine(x, startY, x, startY + totalGridHeight);
        }
        
        // Líneas horizontales
        for (int row = 0; row <= rows; row++) {
            int y = startY + row * (cellSize + gap) - gap/2;
            g2d.drawLine(startX, y, startX + totalGridWidth, y);
        }
    }

    public static void main(String[] args) {
        // Establecer look and feel moderno
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            MemoryTraceLoader loader = new MemoryTraceLoader();
            loader.setVisible(true);
        });
    }
}