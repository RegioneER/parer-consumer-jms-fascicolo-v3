
## 1.1.0 (30-11-2026)

### Bugfix: 3
- [#41503](https://parermine.regione.emilia-romagna.it/issues/41503) Correzione anomalia sulla coda ProducerCodaVersFascicoliQueue: messaggi bloccati "in consegna" 
- [#41409](https://parermine.regione.emilia-romagna.it/issues/41409) Gli oggetti DA TRASFORMARE che generano fascicoli come contenuto raggiungono come ultimo stato VERSATO_A_PING (IN_CORSO_VERS_SACER), mentre i figli ZIP_CON_XML_SACER vanno in CHIUSO_OK
- [#40656](https://parermine.regione.emilia-romagna.it/issues/40656) Errore di marshaling nella risposta del servizio di versamento dopo un fascicolo in timeout

### Novità: 1
- [#39487](https://parermine.regione.emilia-romagna.it/issues/39487) Software improvements

## 1.0.0 (04-12-2025)

### Novità: 1
- [#34678](https://parermine.regione.emilia-romagna.it/issues/34678) Creazione microservizio per versamento fascicolo da PING
