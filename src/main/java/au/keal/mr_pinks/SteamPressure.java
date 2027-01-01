package au.keal.mr_pinks;

/** Blue/Red charges five blocks per second until the safety valve opens. */
final class SteamPressure {
    static final int MAX_TICKS = 120;

    static double launchSpeed(int ticks) {
        return launchSpeed(ticks, .08);
    }

    static double launchSpeed(int ticks, double gravity) {
        double height = ticks * 5.0 / 20.0;
        // Invert the discrete vanilla trajectory for the requested height.
        double low = 0, high = 3;
        for (int i = 0; i < 22; i++) {
            double mid = (low + high) / 2;
            if (ascent(mid, gravity) < height) low = mid;
            else high = mid;
        }
        return high;
    }

    private static double ascent(double speed, double gravity) {
        double height = 0;
        while (speed >= .003) {
            height += speed;
            speed = (speed - gravity) * .98F;
        }
        return height;
    }
}
