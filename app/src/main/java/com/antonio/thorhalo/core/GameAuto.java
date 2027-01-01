package com.antonio.thorhalo.core;
import java.util.List;
/** Implemented by auto.GameAutoImpl(Context). */
public interface GameAuto {
    final class Game { public String packageName, label, presetId, audioProfile; public boolean autoStart; }
    List<Game> games();
    void assign(String packageName, String presetId, String audioProfile, boolean autoStart);
    boolean hasUsageAccess(); android.content.Intent usageAccessSettings();
    void setWatcherEnabled(boolean on); boolean watcherEnabled();
    void launch(String packageName);
}
