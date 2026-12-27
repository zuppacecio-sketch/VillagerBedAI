# Villager Bed AI (Fabric 26.4)

Mod semplice, solo server-side, per Minecraft Java 26.4.x con Fabric.

## Comportamento

- Di notte il villager usa la posizione `HOME` che Minecraft gli ha già assegnato.
- Il villager riceve un `WALK_TARGET` verso quel letto, così il pathfinding vanilla prova a raggiungerlo anche se è lontano.
- Quando arriva, il comportamento vanilla `REST` / `SleepInBed` lo fa dormire nel letto.
- Se il blocco del letto assegnato viene distrutto mentre il chunk è caricato, la memoria `HOME` viene cancellata e la mod cerca di prenotare il letto libero più vicino.
- Senza un letto valido, il villager non viene lasciato gironzolare: la mod cancella il bersaglio di camminata e ferma la navigazione, riprovando a cercare un letto ogni 40 tick.
- La logica viene eseguita sul server, quindi basta installarla sul server (anche in single player).

La mod non forza il caricamento di chunk: Minecraft non può fare pathfinding attraverso zone non caricate senza caricarle. Il viaggio verso letti molto lontani dipende quindi dai chunk che il gioco mantiene disponibili e dai limiti normali della navigazione vanilla.

## Requisiti

- Minecraft Java 26.4.1 (serie 26.4.x)
- Fabric Loader 0.20.1 o successivo
- Fabric API 0.170.1+26.4.1
- Java 25
- Gradle 9.8 o più recente compatibile con Fabric Loom 1.20-SNAPSHOT

## Compilazione

Da questa cartella, con Java 25 e Gradle configurato:

```bash
gradle build
```

Il JAR verrà generato in `build/libs/`.

Copia il JAR nella cartella `mods` del profilo Fabric. Non serve installare la mod sui client quando il server la usa.
