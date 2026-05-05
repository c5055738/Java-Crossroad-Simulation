package mini.projet_dac;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JPanel;
import javax.swing.Timer;
import static mini.projet_dac.MiniProjet_DAC.*;

public class carrefourManager {

    // CONCURRENCY: Swing Timer
    // This timer runs every 1000 milliseconds to update the traffic light countdown.
    // It is event driven and keeps the UI timer updated without using a manual loop.
    static Timer mytimer = new Timer(1000, new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {

            // CONCURRENCY: AtomicBoolean read
            // stopButtonIsActive is shared between the UI and worker threads.
            // AtomicBoolean ensures the latest STOP/START state is safely visible here.
            if (!stopButtonIsActive.get()) {

                // CONCURRENCY: Atomic counter update
                // seconds is shared timing data, so atomic operations avoid unsafe updates.
                seconds.decrementAndGet();
                if (seconds.get() == 0) {
                    seconds.set(duree_de_feu.get() / 1000);
                }
                lightTimer.setText(String.valueOf(seconds.get()));
            }
        }
    });

    // CONCURRENCY: Fair ReentrantLock
    // To protects shared traffic state, and fairness reduces starvation between car threads.
    static Lock verro = new ReentrantLock(true);

    // CONCURRENCY: Condition variables
    // This let cars wait for green lights or empty intersections and avoids busy waiting.
    Condition feuVertVoie1 = verro.newCondition();
    Condition feuVertVoie2 = verro.newCondition();

    // CONCURRENCY: Condition variables for intersection clearance
    // The light controller waits on these conditions until all cars currently inside the intersection have left.
    Condition voie2_Cars_In_Intersection = verro.newCondition();
    Condition voie1_Cars_In_Intersection = verro.newCondition();

    // CONCURRENCY: Prepared condition for car-spacing control.
    // For car-to-car spacing to prevent collisions.
    static Condition carSpacing = verro.newCondition();

    // CONCURRENCY: Thread-safe maps for car position tracking.
    // These maps store each car's current lane and position, so different car threads can keep a safe distance.
    static ConcurrentHashMap<Integer, Integer> voie1CarPositions = new ConcurrentHashMap<>();
    static ConcurrentHashMap<Integer, Integer> voie2CarPositions = new ConcurrentHashMap<>();
    static ConcurrentHashMap<Integer, Integer> voie1CarLanes = new ConcurrentHashMap<>();
    static ConcurrentHashMap<Integer, Integer> voie2CarLanes = new ConcurrentHashMap<>();

    // CONCURRENCY: Fair Semaphores for lane-start control
    // Semaphores control car entry in each lane, they keep a safe starting gap between cars.
    static Semaphore[] voie1LaneStartGuards = {
            new Semaphore(1, true), new Semaphore(1, true), new Semaphore(1, true), new Semaphore(1, true)
    };

    // CONCURRENCY: Same lane-start protection for road 2.
    static Semaphore[] voie2LaneStartGuards = {
            new Semaphore(1, true), new Semaphore(1, true), new Semaphore(1, true), new Semaphore(1, true)
    };

    boolean feuVert1 = true;
    boolean feuVert2 = false;
    int nmbrVoitureIntersection = 0;

    // CONCURRENCY: Condition for safe timer restart
    // Condition used when light duration is changed, It waits until the new setting can be applied safely.
    static Condition mainRestartTimer = verro.newCondition();

    // CONCURRENCY: AtomicBoolean flag
    // It showing whether the timer is stopped for a duration update.
    static AtomicBoolean mainStopedTheTimer = new AtomicBoolean(false);

    // CONCURRENCY: Semaphore for global STOP / START control
    // Semaphore used for STOP / START and pauses worker threads safely.
    static Semaphore restart = new Semaphore(0, true);

    int[] voie1PositionPossible = {420, 470, 530, 580};
    int[] voie2PositionPossible = {327, 369, 457, 500};

    // Fixed stop lines for red-light waiting.
    // These values should not move, otherwise cars may stop in the middle of the road.
    private static final int VOIE1_STOP_LINE = 225;
    private static final int VOIE2_STOP_LINE = 310;

    // CONCURRENCY: Safe following distance
    // This value prevents the rear car from getting too close to the front car in the same lane.
    private static final int SAFE_GAP = 90;

    // CONCURRENCY: AtomicIntegerArray kept for compatibility with the original design.
    // The final stopping logic now uses fixed stop lines plus car-spacing conditions.
    int[] voit1stopPosition = {225, 225, 225, 225};
    AtomicIntegerArray voit1stopPositionAtomic = new AtomicIntegerArray(voit1stopPosition);
    int[] voit2stopPosition = {310, 310, 310, 310};
    AtomicIntegerArray voit2stopPositionAtomic = new AtomicIntegerArray(voit2stopPosition);

    public void Intersection() {

        // CONCURRENCY: Pause gate using Semaphore
        // Pause light controller when STOP is active and semaphore blocks the thread without busy waiting.
        try {
            if (stopButtonIsActive.get()) {
                restart.acquire();
            }
        } catch (InterruptedException ex) {
            System.out.println(ex.getMessage());
        }

        // CONCURRENCY: Enter critical section
        // The light state and intersection counter are shared between threads, so they must be protected by the same lock.
        verro.lock();
        try {
            if (mytimer.isRunning()) {
                mytimer.stop();
                feuVoie1Orange.setEnabled(true);
                feuVoie2Orange.setEnabled(true);
                feuVoie1Green.setEnabled(false);
                feuVoie2Red.setEnabled(false);
                feuVoie1Red.setEnabled(false);
                feuVoie2Green.setEnabled(false);
            }

            if (feuVert1) {

                feuVert1 = false;

                // CONCURRENCY: Condition wait until all cars leave the intersection.
                // This prevents lights changing while cars are still crossing.
                while (nmbrVoitureIntersection != 0) {
                    voie1_Cars_In_Intersection.await();
                }

                feuVert2 = true;
                feuVoie1Orange.setEnabled(false);
                feuVoie2Orange.setEnabled(false);
                feuVoie1Green.setEnabled(false);
                feuVoie2Red.setEnabled(false);
                feuVoie1Red.setEnabled(true);
                feuVoie2Green.setEnabled(true);

                // CONCURRENCY: Wake all voie 2 cars waiting for green light.
                // signalAll is needed because multiple car threads may be waiting.
                feuVertVoie2.signalAll();

            } else {

                feuVert2 = false;

                // CONCURRENCY: Condition wait until all cars leave the intersection.
                // This prevents lights changing while cars are still crossing.
                while (nmbrVoitureIntersection != 0) {
                    voie2_Cars_In_Intersection.await();
                }

                feuVert1 = true;
                feuVoie1Orange.setEnabled(false);
                feuVoie2Orange.setEnabled(false);
                feuVoie1Green.setEnabled(true);
                feuVoie2Red.setEnabled(true);
                feuVoie1Red.setEnabled(false);
                feuVoie2Green.setEnabled(false);

                // CONCURRENCY: Wake all waiting road 1 car threads.
                feuVertVoie1.signalAll();
            }

            // CONCURRENCY: Wake cars waiting for spacing after light switching.
            // Some cars may be waiting behind a stopped car, so signal them to re-check spacing.
            carSpacing.signalAll();

            // CONCURRENCY: Wait for safe timer update if light duration changed.
            if (mainStopedTheTimer.get()) {
                mainRestartTimer.await();
            }
            seconds.set(duree_de_feu.get() / 1000);
            lightTimer.setText(String.valueOf(seconds.get()));
            mytimer.start();

        } catch (InterruptedException ex) {
            System.out.println(ex.getMessage());
        } finally {

            // CONCURRENCY: Always release the lock.
            // This prevents deadlock if an exception occurs.
            verro.unlock();
        }
    }

    private void moveVoie1Safely(JPanel C, int p, int j, int vitess) throws InterruptedException {

        int carId = System.identityHashCode(C);

        // CONCURRENCY: Car-spacing monitor
        // The lock protects the lane-position maps while this car checks the car in front.
        // A car waits on the Condition when the safe distance is not available.
        verro.lock();
        try {
            while (true) {
                boolean safe = true;

                for (Integer otherCarId : voie1CarPositions.keySet()) {
                    if (otherCarId == carId) {
                        continue;
                    }

                    Integer otherLane = voie1CarLanes.get(otherCarId);
                    Integer otherPosition = voie1CarPositions.get(otherCarId);

                    if (otherLane != null && otherPosition != null && otherLane == p) {
                        if (otherPosition > j && otherPosition - j < SAFE_GAP) {
                            safe = false;
                            break;
                        }
                    }
                }

                if (safe) {
                    voie1CarLanes.put(carId, p);
                    voie1CarPositions.put(carId, j);
                    break;
                }

                carSpacing.await();
            }
        } finally {
            verro.unlock();
        }

        C.setBounds(voie1PositionPossible[p - 1], j, 30, 60);
        Thread.sleep(vitess);

        // CONCURRENCY: Condition signal
        // After this car moves, waiting cars can re-check whether enough space is available.
        verro.lock();
        try {
            carSpacing.signalAll();
        } finally {
            verro.unlock();
        }
    }

    private void moveVoie2Safely(JPanel C, int p, int j, int vitess) throws InterruptedException {

        int carId = System.identityHashCode(C);

        // CONCURRENCY: Car-spacing monitor
        // The lock protects the lane-position maps while this car checks the car in front.
        // A car waits on the Condition when the safe distance is not available.
        verro.lock();
        try {
            while (true) {
                boolean safe = true;

                for (Integer otherCarId : voie2CarPositions.keySet()) {
                    if (otherCarId == carId) {
                        continue;
                    }

                    Integer otherLane = voie2CarLanes.get(otherCarId);
                    Integer otherPosition = voie2CarPositions.get(otherCarId);

                    if (otherLane != null && otherPosition != null && otherLane == p) {
                        if (otherPosition > j && otherPosition - j < SAFE_GAP) {
                            safe = false;
                            break;
                        }
                    }
                }

                if (safe) {
                    voie2CarLanes.put(carId, p);
                    voie2CarPositions.put(carId, j);
                    break;
                }

                carSpacing.await();
            }
        } finally {
            verro.unlock();
        }

        C.setBounds(j, voie2PositionPossible[p - 1], 60, 30);
        Thread.sleep(vitess);

        // CONCURRENCY: Condition signal
        // After this car moves, waiting cars can re-check whether enough space is available.
        verro.lock();
        try {
            carSpacing.signalAll();
        } finally {
            verro.unlock();
        }
    }

    public void traversee1(JPanel C, int p, int vitess) {

        try {

            // CONCURRENCY: Lane-start Semaphore
            // Reserve this so the next car cannot spawn too close in the same lane.
            voie1LaneStartGuards[p - 1].acquire();
            boolean laneStartReleased = false;

            // Ensure stop-line logic is applied exactly once per car to avoid race-condition skips.
            boolean hasHandledStopLine = false;

            for (int j = -60; j < 830; j++) {

                // CONCURRENCY: Release lane-start Semaphore after the car moves forward.
                // This allows the next car to enter safely.
                if (!laneStartReleased && j >= 30) {
                    voie1LaneStartGuards[p - 1].release();
                    laneStartReleased = true;
                }

                try {
                    // CONCURRENCY: Pause gate using Semaphore
                    if (stopButtonIsActive.get()) {
                        restart.acquire();
                    }
                } catch (InterruptedException ex) {
                    System.out.println(ex.getMessage());
                }

                // Handle fixed red-light stop line logic once per car.
                // The stop line must not move, otherwise cars may stop in the middle of the road.
                if (!hasHandledStopLine && j >= VOIE1_STOP_LINE) {
                    hasHandledStopLine = true;

                    // Move the car exactly to the red-light stop line before waiting.
                    // If the light is red, the first waiting car stops on the line.
                    moveVoie1Safely(C, p, VOIE1_STOP_LINE, vitess);

                    verro.lock();
                    try {
                        // CONCURRENCY: Condition synchronization
                        // Wait while the light is not green.
                        while (!feuVert1) {
                            feuVertVoie1.await();
                        }

                        // Count this car as inside the intersection.
                        // The light controller uses this to switch lights safely.
                        nmbrVoitureIntersection++;

                    } finally {
                        verro.unlock();
                    }

                    circuler("Voie 1", C, p, VOIE1_STOP_LINE, vitess);

                    verro.lock();
                    try {
                        // CONCURRENCY: Update shared intersection counter
                        // Remove this car from the intersection count.
                        // If it was the last car, notify the light controller.
                        nmbrVoitureIntersection--;
                        if (nmbrVoitureIntersection == 0 && !feuVert1) {
                            voie1_Cars_In_Intersection.signal();
                        }

                        // CONCURRENCY: Wake cars waiting for spacing after the intersection clears.
                        carSpacing.signalAll();
                    } finally {
                        verro.unlock();
                    }

                    // Continue from the intersection exit and drive to the screen edge before hiding.
                    j = 554;
                }

                moveVoie1Safely(C, p, j, vitess);
            }

            // CONCURRENCY: Safety release for lane-start Semaphore
            // Safety release in case the car exits early before reaching the normal release point.
            if (!laneStartReleased) {
                voie1LaneStartGuards[p - 1].release();
            }

            // CONCURRENCY: Remove finished car from shared tracking maps
            // This prevents old car positions from blocking future cars.
            verro.lock();
            try {
                int carId = System.identityHashCode(C);
                voie1CarPositions.remove(carId);
                voie1CarLanes.remove(carId);
                carSpacing.signalAll();
            } finally {
                verro.unlock();
            }

            // Hide only after reaching the vertical edge (bottom of the driving area).
            C.setVisible(false);

        } catch (InterruptedException ex) {
            Logger.getLogger(carrefourManager.class.getName()).log(Level.SEVERE, null, ex);
        }

    }

    public void traversee2(JPanel C, int p, int vitess) {

        try {
            // CONCURRENCY: Lane-start Semaphore
            // Reserve this lane start so the next car cannot spawn too close in the same lane.
            voie2LaneStartGuards[p - 1].acquire();
            boolean laneStartReleased = false;

            // Ensure stop-line logic is applied exactly once per car to avoid race-condition skips.
            boolean hasHandledStopLine = false;

            for (int j = -60; j < 1035; j++) {

                // Release lane start after the car moves forward.
                // This allows the next car to enter safely.
                if (!laneStartReleased && j >= 30) {
                    voie2LaneStartGuards[p - 1].release();
                    laneStartReleased = true;
                }

                try {
                    if (stopButtonIsActive.get()) {
                        // CONCURRENCY: Pause gate using Semaphore
                        restart.acquire();
                    }
                } catch (InterruptedException ex) {
                    System.out.println(ex.getMessage());
                }

                // Handle fixed red-light stop line logic once per car.
                // The stop line must not move, otherwise cars may stop in the middle of the road.
                if (!hasHandledStopLine && j >= VOIE2_STOP_LINE) {
                    hasHandledStopLine = true;

                    // Move the car exactly to the red-light stop line before waiting.
                    // If the light is red, the first waiting car stops on the line.
                    moveVoie2Safely(C, p, VOIE2_STOP_LINE, vitess);

                    verro.lock();
                    try {
                        // Wait while the light is not green.
                        // Condition avoids busy waiting and prevents red-light crossing.
                        while (!feuVert2) {
                            feuVertVoie2.await();
                        }

                        // Critical section:
                        // This increment is protected so the light manager knows
                        // this car is already inside the intersection.
                        nmbrVoitureIntersection++;

                    } finally {
                        verro.unlock();
                    }

                    circuler("Voie 2", C, p, VOIE2_STOP_LINE, vitess);

                    verro.lock();
                    try {
                        // Remove this car from the intersection count.
                        // If it was the last car, notify the light controller.
                        nmbrVoitureIntersection--;
                        if (nmbrVoitureIntersection == 0 && !feuVert2) {
                            voie2_Cars_In_Intersection.signal();
                        }

                        // CONCURRENCY: Wake cars waiting for spacing after the intersection clears.
                        carSpacing.signalAll();
                    } finally {
                        verro.unlock();
                    }

                    // Continue from the intersection exit and drive to the screen edge before hiding.
                    j = 639;
                }

                moveVoie2Safely(C, p, j, vitess);
            }

            // Safety release in case the car exits early before reaching the normal release point.
            if (!laneStartReleased) {
                voie2LaneStartGuards[p - 1].release();
            }

            // CONCURRENCY: Remove finished car from shared tracking maps
            // This prevents old car positions from blocking future cars.
            verro.lock();
            try {
                int carId = System.identityHashCode(C);
                voie2CarPositions.remove(carId);
                voie2CarLanes.remove(carId);
                carSpacing.signalAll();
            } finally {
                verro.unlock();
            }

            // Hide only after reaching the horizontal edge (right side of the driving area).
            C.setVisible(false);

        } catch (InterruptedException ex) {
            Logger.getLogger(carrefourManager.class.getName()).log(Level.SEVERE, null, ex);
        }

    }

    public void circuler(String laVoie, JPanel C, int p, int possitionCirculation, int vitess) {

        try {
            if (laVoie.equals("Voie 1")) {

                for (int j = possitionCirculation; j < 555; j++) {// --> 555 la fin de carrfeur
                    try {
                        if (stopButtonIsActive.get()) {
                            restart.acquire();
                        }
                    } catch (InterruptedException ex) {
                        System.out.println(ex.getMessage());
                    }

                    moveVoie1Safely(C, p, j, vitess);
                }

            } else if (laVoie.equals("Voie 2")) {

                for (int j = possitionCirculation; j < 640; j++) {
                    try {
                        if (stopButtonIsActive.get()) {
                            restart.acquire();
                        }
                    } catch (InterruptedException ex) {
                        System.out.println(ex.getMessage());
                    }

                    moveVoie2Safely(C, p, j, vitess);
                }
            }

        } catch (InterruptedException ex) {
            Logger.getLogger(carrefourManager.class.getName()).log(Level.SEVERE, null, ex);
        }

    }
}