// IMapVoice.aidl
package app.seb3thehacker.gearslip.api;

/**
 * Lets the map app in the car play its own spoken directions on the car's directions channel.
 * Bind it with the action app.seb3thehacker.gearslip.action.MAP_VOICE, in the package that
 * CarContext.getHostInfo() names. Gearslip answers only the map app it is showing.
 *
 * Methods keep their order, and new ones go at the end: the order is what both sides agree on.
 */
interface IMapVoice {
    /** The version of this interface the host speaks. This file is version 2. */
    int version();

    /**
     * The format to send, as {sample rate, channels}, for 16-bit PCM. Empty when the car can't
     * take the voice now. An answer that isn't empty keeps Gearslip's own spoken turns quiet
     * while this map app is the one shown.
     */
    int[] claim();

    /**
     * Plays one prompt. Write little-endian PCM in the claimed format to the other end of the
     * pipe, about 100 ms ahead of play, and close it when the prompt ends. A newer prompt
     * replaces one still playing. A pipe left open with nothing written for two seconds ends
     * its prompt. False when Gearslip refuses it: play the prompt on the phone instead.
     */
    boolean speak(in ParcelFileDescriptor pcm);

    /**
     * Where the route ends, as {latitude, longitude}; null or empty when no route runs. Call it
     * when a route starts and when its end moves. The Car App Library's Trip has only the
     * destination's name. Gearslip marks the place on its own map. It leaves the phone only if
     * the driver chooses that in Gearslip. Since version 2: call it only when version() answers
     * 2 or more.
     */
    void destination(in double[] place);

    /**
     * The whole route, as {latitude, longitude, latitude, longitude, ...} in driving order; null
     * or empty when no route runs. Call it when a route starts and after each reroute, in place of
     * destination(): the last point is where the route ends. Thin the line to 4,000 points or
     * fewer. Gearslip draws it on its own map, under the same terms as destination(). Since
     * version 2.
     */
    void route(in double[] points);

    /**
     * The slow stretches of the last route(), as {start, end, level, start, end, level, ...}; null
     * or empty for none. Start and end are fractions of the route's length, from 0 to 1. Level is
     * 1 for moderate, 2 for heavy, and 3 for severe. Call it after route(), which clears it, and
     * whenever the traffic changes. 200 stretches at most. Since version 2.
     */
    void traffic(in double[] stretches);
}
