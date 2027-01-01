package com.antonio.thorhalo.core;
/** Implemented by auto.AudioUpgradeImpl(Context); settings persist, effects held by auto service. */
public interface AudioUpgrade {
    String[] profiles(); String activeProfile(); void apply(String profile); void off();
    short[] bandFrequenciesHz(); float[] bandGainsDb(); void setBandGainDb(int band, float db);
    int bass(); void setBass(int pct); int surround(); void setSurround(int pct); int loudness(); void setLoudness(int pct);
    /** Plain sentence about what works on this device. */
    String status();
}
