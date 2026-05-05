package mini.projet_dac;

import java.util.logging.Level;
import java.util.logging.Logger;
import static mini.projet_dac.MiniProjet_DAC.duree_de_feu;


public class lightManager extends Thread {
    
    carrefourManager gestionnaire;
    
    
    public lightManager(carrefourManager gestionnaire){
        
        this.gestionnaire = gestionnaire;
    
    }
    
    @Override
    public void run(){
        // Keep the light controller thread alive for the whole app lifecycle.
        while(true){
            try {
                gestionnaire.Intersection();
                sleep(duree_de_feu.get());
            } catch (InterruptedException ex) {
                // Respect interruption and stop this controller thread cleanly.
                Thread.currentThread().interrupt();
                Logger.getLogger(lightManager.class.getName()).log(Level.SEVERE, null, ex);
                return;
            }
        }
    }
}
