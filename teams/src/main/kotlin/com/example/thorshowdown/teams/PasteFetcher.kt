package com.example.thorshowdown.teams

/** Downloads a paste. The only part of importing that touches the network. */
public interface PasteFetcher {
    /** The paste [pasteId] as PokePaste's JSON. Throws [java.io.IOException] if it can't be fetched. */
    public suspend fun fetch(pasteId: String): String
}
