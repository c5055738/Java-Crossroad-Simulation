package mini.projet_dac;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import static java.lang.Thread.sleep;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import static mini.projet_dac.carrefourManager.*;

public class MiniProjet_DAC extends JFrame {

    carrefourManager carrefour;          // carrefour manager
    lightManager changeFeu;              // light manager

    // CONCURRENCY: Producer Thread
    // This thread creates new car threads during the simulation.
    // It runs separately from the Swing Event Dispatch Thread so car creation does not block the UI.
    Thread createCars;

    // Swing components for the graphic interface
    private JPanel containerPanel;
    private JPanel settingPanel;
    private JButton stopButton;
    private JButton startButton;
    private JLabel timerLabel;
    static JLabel lightTimer;
    private JLabel tittleLabel;
    private JLabel speedLabel;
    private JLabel trafficLabel;
    private JLabel lightDurationLabel;
    private JLabel carCountLabel;
    private JSlider speedSlider;
    private JSlider trafficGrowthSlider;
    private JSlider lightDurationSlider;
    private JSlider carCountSlider;
    private imgVoitureVoie1 C1;
    private imgVoitureVoie2 C2;
    static JLabel feuVoie1Green;
    static JLabel feuVoie1Orange;
    static JLabel feuVoie1Red;
    private JPanel feuVoie1Panel;
    static JLabel feuVoie2Green;
    static JLabel feuVoie2Orange;
    static JLabel feuVoie2Red;
    private JPanel feuVoie2Panel;
    private backgroundPanel crossroadPanel;

    // CONCURRENCY: AtomicInteger shared setting
    // duree_de_feu is shared between the Swing slider, timer, and traffic light manager.
    // AtomicInteger makes updates safely visible across threads.
    static AtomicInteger duree_de_feu = new AtomicInteger(10000);

    int speed = 4;
    int circulationGrow = (new Random().nextInt(8) + 1) * 1000;
    int carsPerWave = 3;

    // CONCURRENCY: AtomicInteger timer value
    // seconds is updated by the timer and read by the UI.
    static AtomicInteger seconds = new AtomicInteger(duree_de_feu.get() / 1000);

    // CONCURRENCY: AtomicBoolean shared flag
    // settingChanged tells the producer thread that speed or light duration has changed.
    AtomicBoolean settingChanged = new AtomicBoolean(false);

    // CONCURRENCY: AtomicInteger shared counter
    // carNumberInTheStreet counts active car threads on the road.
    static AtomicInteger carNumberInTheStreet = new AtomicInteger(0);

    // CONCURRENCY: CountDownLatch
    // This waits for cars already on the road to finish before applying setting changes.
    static CountDownLatch carCounterInTheStreet;

    // CONCURRENCY: AtomicBoolean shared stop flag
    // This flag is updated by Swing buttons and read by worker threads.
    static AtomicBoolean stopButtonIsActive = new AtomicBoolean(true);

    public MiniProjet_DAC() {

        //<editor-fold defaultstate="collapsed" desc="initialisation of the swing components and configuration of their layout">
        containerPanel = new JPanel();
        settingPanel = new JPanel();
        crossroadPanel = new backgroundPanel();
        feuVoie2Panel = new JPanel();
        feuVoie2Red = new JLabel();
        feuVoie2Orange = new JLabel();
        feuVoie2Green = new JLabel();
        feuVoie1Panel = new JPanel();
        feuVoie1Red = new JLabel();
        feuVoie1Orange = new JLabel();
        feuVoie1Green = new JLabel();
        timerLabel = new JLabel();
        lightTimer = new JLabel();
        tittleLabel = new JLabel();
        speedLabel = new JLabel();
        speedSlider = new JSlider();
        trafficLabel = new JLabel();
        trafficGrowthSlider = new JSlider();
        lightDurationSlider = new JSlider();
        lightDurationLabel = new JLabel();
        carCountLabel = new JLabel();
        carCountSlider = new JSlider();
        stopButton = new JButton();
        startButton = new JButton();

        crossroadPanel.setLayout(null);
        crossroadPanel.setBounds(0, 0, 1035, 840);

        feuVoie2Panel.setLayout(null);

        feuVoie2Red.setBackground(new java.awt.Color(255, 255, 255));
        feuVoie2Red.setBounds(0, 0, 35, 30);
        feuVoie2Red.setIcon(new javax.swing.ImageIcon("lights/1.png"));
        feuVoie2Red.setEnabled(false);
        feuVoie2Panel.add(feuVoie2Red);

        feuVoie2Orange.setBounds(35, 0, 35, 30);
        feuVoie2Orange.setIcon(new javax.swing.ImageIcon("lights/3.jpg"));
        feuVoie2Orange.setEnabled(false);
        feuVoie2Panel.add(feuVoie2Orange);

        feuVoie2Green.setBounds(70, 0, 35, 30);
        feuVoie2Green.setIcon(new javax.swing.ImageIcon("lights/2.jpg"));
        feuVoie2Green.setEnabled(false);
        feuVoie2Panel.add(feuVoie2Green);

        feuVoie2Panel.setBounds(270, 540, 105, 30);
        crossroadPanel.add(feuVoie2Panel);

        feuVoie1Panel.setLayout(null);

        feuVoie1Red.setBounds(0, 0, 30, 35);
        feuVoie1Red.setIcon(new javax.swing.ImageIcon("lights/1*.png"));
        feuVoie1Red.setEnabled(false);
        feuVoie1Panel.add(feuVoie1Red);

        feuVoie1Orange.setBounds(0, 35, 30, 35);
        feuVoie1Orange.setIcon(new javax.swing.ImageIcon("lights/3*.jpg"));
        feuVoie1Orange.setEnabled(false);
        feuVoie1Panel.add(feuVoie1Orange);

        feuVoie1Green.setBounds(0, 70, 30, 35);
        feuVoie1Green.setIcon(new javax.swing.ImageIcon("lights/2*.jpg"));
        feuVoie1Green.setEnabled(false);
        feuVoie1Panel.add(feuVoie1Green);

        feuVoie1Panel.setBounds(630, 180, 30, 105);
        crossroadPanel.add(feuVoie1Panel);

        containerPanel.add(crossroadPanel);

        settingPanel.setBackground(new java.awt.Color(255, 255, 255));
        settingPanel.setLayout(null);

        timerLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 36));
        timerLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        timerLabel.setText("Timer :");
        timerLabel.setBounds(50, 110, 120, 50);
        settingPanel.add(timerLabel);

        lightTimer.setFont(new java.awt.Font("Myanmar MN", 0, 36));
        lightTimer.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lightTimer.setBackground(new java.awt.Color(255, 255, 255));
        lightTimer.setForeground(new java.awt.Color(255, 0, 51));
        lightTimer.setBorder(new javax.swing.border.LineBorder(new java.awt.Color(0, 0, 0), 1, true));
        lightTimer.setOpaque(true);
        lightTimer.setText(String.valueOf(seconds.get()));
        lightTimer.setBounds(200, 110, 120, 50);
        settingPanel.add(lightTimer);

        tittleLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 36));
        tittleLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        tittleLabel.setText("SETTINGS :");
        tittleLabel.setBounds(10, 10, 400, 70);
        settingPanel.add(tittleLabel);

        speedLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 24));
        speedLabel.setText("Speed :");
        speedLabel.setBounds(10, 200, 150, 50);
        settingPanel.add(speedLabel);

        speedSlider.setBackground(new java.awt.Color(230, 230, 230));
        speedSlider.setForeground(new java.awt.Color(0, 0, 0));
        speedSlider.setValue(speed);
        speedSlider.setMinimum(1);
        speedSlider.setMaximum(8);
        speedSlider.setMajorTickSpacing(1);
        speedSlider.setMinorTickSpacing(1);
        speedSlider.setPaintLabels(true);
        speedSlider.setPaintTicks(true);
        speedSlider.setSnapToTicks(true);
        speedSlider.setOpaque(true);
        speedSlider.addChangeListener(new ChangeListener() {
            public void stateChanged(ChangeEvent event) {

                // CONCURRENCY: AtomicBoolean and CountDownLatch coordination
                // The first setting change creates a latch based on the current number of active cars.
                // The producer thread waits on this latch before applying the new setting.
                if (!settingChanged.get()) {
                    settingChanged.set(true);
                    carCounterInTheStreet = new CountDownLatch(carNumberInTheStreet.get());
                }

                speed = 8 - speedSlider.getValue() + 1;
            }
        });
        speedSlider.setBounds(10, 260, 380, 50);
        settingPanel.add(speedSlider);

        trafficLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 24));
        trafficLabel.setText("Traffic Growth :");
        trafficLabel.setBounds(10, 320, 200, 50);
        settingPanel.add(trafficLabel);

        trafficGrowthSlider.setBackground(new java.awt.Color(230, 230, 230));
        trafficGrowthSlider.setForeground(new java.awt.Color(0, 0, 0));
        trafficGrowthSlider.setValue(circulationGrow / 1000);
        trafficGrowthSlider.setMaximum(8);
        trafficGrowthSlider.setMinimum(1);
        trafficGrowthSlider.setMajorTickSpacing(1);
        trafficGrowthSlider.setMinorTickSpacing(1);
        trafficGrowthSlider.setPaintLabels(true);
        trafficGrowthSlider.setPaintTicks(true);
        trafficGrowthSlider.setSnapToTicks(true);
        trafficGrowthSlider.setOpaque(true);
        trafficGrowthSlider.addChangeListener(new ChangeListener() {
            public void stateChanged(ChangeEvent event) {
                circulationGrow = trafficGrowthSlider.getValue() * 1000;
            }
        });
        trafficGrowthSlider.setBounds(10, 380, 380, 50);
        settingPanel.add(trafficGrowthSlider);

        lightDurationSlider.setBackground(new java.awt.Color(230, 230, 230));
        lightDurationSlider.setForeground(new java.awt.Color(0, 0, 0));
        lightDurationSlider.setValue(duree_de_feu.get() / 1000);
        lightDurationSlider.setMaximum(20);
        lightDurationSlider.setMinimum(5);
        lightDurationSlider.setMajorTickSpacing(1);
        lightDurationSlider.setMinorTickSpacing(1);
        lightDurationSlider.setPaintLabels(true);
        lightDurationSlider.setPaintTicks(true);
        lightDurationSlider.setSnapToTicks(true);
        lightDurationSlider.setOpaque(true);
        lightDurationSlider.addChangeListener(new ChangeListener() {
            public void stateChanged(ChangeEvent event) {

                // CONCURRENCY: AtomicInteger and CountDownLatch coordination
                // duree_de_feu is updated atomically because it is shared with the traffic light thread.
                // The latch prevents the new duration from being applied while old cars are still moving.
                if (!settingChanged.get()) {
                    settingChanged.set(true);
                    carCounterInTheStreet = new CountDownLatch(carNumberInTheStreet.get());
                }

                duree_de_feu.set(lightDurationSlider.getValue() * 1000);

                // CONCURRENCY: AtomicBoolean signal
                // This flag tells carrefourManager to stop and restart the timer safely.
                mainStopedTheTimer.set(true);
            }
        });
        lightDurationSlider.setBounds(10, 510, 380, 50);
        settingPanel.add(lightDurationSlider);

        lightDurationLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 24));
        lightDurationLabel.setText("Light Duration :");
        lightDurationLabel.setBounds(10, 440, 200, 50);
        settingPanel.add(lightDurationLabel);

        carCountLabel.setFont(new java.awt.Font("Chalkboard SE", 0, 24));
        carCountLabel.setText("Number of Cars :");
        carCountLabel.setBounds(10, 570, 220, 50);
        settingPanel.add(carCountLabel);

        carCountSlider.setBackground(new java.awt.Color(230, 230, 230));
        carCountSlider.setForeground(new java.awt.Color(0, 0, 0));
        carCountSlider.setValue(carsPerWave);
        carCountSlider.setMaximum(5);
        carCountSlider.setMinimum(1);
        carCountSlider.setMajorTickSpacing(1);
        carCountSlider.setMinorTickSpacing(1);
        carCountSlider.setPaintLabels(true);
        carCountSlider.setPaintTicks(true);
        carCountSlider.setSnapToTicks(true);
        carCountSlider.setOpaque(true);
        carCountSlider.addChangeListener(new ChangeListener() {
            public void stateChanged(ChangeEvent event) {
                carsPerWave = carCountSlider.getValue();
            }
        });
        carCountSlider.setBounds(10, 630, 380, 50);
        settingPanel.add(carCountSlider);

        stopButton.setFont(new java.awt.Font("Chalkboard SE", 0, 18));
        stopButton.setText("STOP");
        stopButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent arg0) {
                startButton.setEnabled(true);
                stopButton.setEnabled(false);

                // CONCURRENCY: AtomicBoolean write
                // This shared flag tells the producer, car threads, and light thread to pause.
                stopButtonIsActive.set(true);
            }
        });
        stopButton.setBounds(210, 740, 130, 50);
        settingPanel.add(stopButton);

        startButton.setFont(new java.awt.Font("Chalkboard SE", 0, 18));
        startButton.setText("START");
        startButton.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent arg0) {
                creationNewCars(arg0);
            }
        });
        settingPanel.add(startButton);
        startButton.setBounds(50, 740, 130, 50);

        settingPanel.setBounds(1035, 0, 400, 840);
        containerPanel.add(settingPanel);

        containerPanel.setLayout(null);
        containerPanel.setBounds(0, 0, 1440, 840);

        setResizable(false);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(0, 0, 1440, 830);
        add(containerPanel);
        //</editor-fold>
    }

    private imgVoitureVoie1 createVoie1CarPanel() {

        // CONCURRENCY: Swing EDT UI creation
        // This method creates a voie 1 car panel.
        // It must be called on the Event Dispatch Thread to keep Swing updates thread-safe.
        imgVoitureVoie1 voie1Panel = new imgVoitureVoie1();
        voie1Panel.setOpaque(true);
        voie1Panel.setBounds(0, -60, 30, 60);
        crossroadPanel.add(voie1Panel);
        return voie1Panel;
    }

    private imgVoitureVoie2 createVoie2CarPanel() {

        // CONCURRENCY: Swing EDT UI creation
        // This method creates a voie 2 car panel.
        // It must be called on the Event Dispatch Thread to keep Swing updates thread-safe.
        imgVoitureVoie2 voie2Panel = new imgVoitureVoie2();
        voie2Panel.setOpaque(true);
        voie2Panel.setBounds(-60, 0, 60, 30);
        crossroadPanel.add(voie2Panel);
        return voie2Panel;
    }

    private void runOnEventDispatchThreadAndWait(Runnable task) {

        // CONCURRENCY: SwingUtilities.invokeAndWait
        // The producer thread cannot directly modify Swing components.
        // This method moves Swing panel creation to the Event Dispatch Thread and waits until it finishes.
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
            return;
        }

        try {
            SwingUtilities.invokeAndWait(task);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to run task on EDT", ex);
        }
    }

    public void creationNewCars(ActionEvent e) {

        startButton.setEnabled(false);
        stopButton.setEnabled(true);

        if (stopButtonIsActive.get()) {

            // CONCURRENCY: Semaphore release
            // restart releases permits to resume paused car threads, producer thread, and light thread.
            restart.release(carNumberInTheStreet.get() + 2);
        }

        stopButtonIsActive.set(false);
        mainStopedTheTimer.set(false);

        if (carrefour == null) {
            carrefour = new carrefourManager();

            changeFeu = new lightManager(carrefour);

            // CONCURRENCY: Traffic light controller thread
            // This thread runs independently and controls the traffic light cycle.
            changeFeu.start();

            // CONCURRENCY: Producer Thread
            // This thread repeatedly creates car panels on the EDT and starts car worker threads.
            createCars = new Thread(new Runnable() {
                @Override
                public void run() {
                    int voie1Position;
                    int voie2Position;

                    while (true) {
                        try {
                            if (stopButtonIsActive.get()) {

                                // CONCURRENCY: Semaphore acquire
                                // When STOP is active, the producer thread waits here until START releases a permit.
                                restart.acquire();
                                sleep(500);
                            }
                        } catch (InterruptedException ex) {
                            System.out.println(ex.getMessage());
                        }

                        try {
                            sleep(circulationGrow);

                            if (settingChanged.get()) {

                                // CONCURRENCY: CountDownLatch await
                                // The producer waits until current car threads finish before applying changed settings.
                                carCounterInTheStreet.await();
                                settingChanged.set(false);

                                if (mainStopedTheTimer.get()) {

                                    // CONCURRENCY: Lock and Condition signal
                                    // The producer locks the shared monitor before signalling the traffic light timer restart.
                                    verro.lock();
                                    try {
                                        mainStopedTheTimer.set(false);
                                        mainRestartTimer.signal();
                                    } finally {
                                        verro.unlock();
                                    }
                                }
                            }
                        } catch (InterruptedException ex) {
                            Logger.getLogger(carrefourManager.class.getName()).log(Level.SEVERE, null, ex);
                        }

                        for (int i = 0; i < carsPerWave; i++) {
                            voie1Position = (new Random().nextInt(4)) + 1;
                            voie2Position = (new Random().nextInt(4)) + 1;

                            // CONCURRENCY: EDT handoff before starting car threads
                            // Car panels are created on the EDT first, then worker threads can safely move them.
                            runOnEventDispatchThreadAndWait(() -> {
                                C1 = createVoie1CarPanel();
                                C2 = createVoie2CarPanel();
                            });

                            voitureV1_V2 voitureVoie1;
                            voitureV2_V1 voitureVoie2;

                            voitureVoie1 = new voitureV1_V2(carrefour, C1, voie1Position, voie1Position * speed);
                            voitureVoie2 = new voitureV2_V1(carrefour, C2, voie2Position, voie2Position * speed);

                            // CONCURRENCY: Car worker threads
                            // Each car runs in its own thread so vehicles can move independently.
                            voitureVoie1.start();
                            voitureVoie2.start();

                            try {
                                sleep(250);
                            } catch (InterruptedException ex) {
                                Logger.getLogger(carrefourManager.class.getName()).log(Level.SEVERE, null, ex);
                            }
                        }
                    }
                }
            });

            // CONCURRENCY: Start producer thread
            // This begins continuous car creation without blocking the Swing UI.
            createCars.start();
        }
    }

    public static void main(String[] args) {

        // CONCURRENCY: Swing Event Dispatch Thread
        // Swing UI must be created and shown on the EDT to avoid thread-safety issues.
        SwingUtilities.invokeLater(() -> {
            new MiniProjet_DAC().setVisible(true);
        });
    }
}