package net.mcreator.cbcgc.menu;

/** Common positions for the physical row of samples and the player's inventory. */
public interface CbcGcLabMenu {
    int data(int index);
    boolean working();
    int[] slotPositions();
    int SAMPLE_Y=41, PLAYER_X=37, PLAYER_Y=133, HOTBAR_Y=191;
}
