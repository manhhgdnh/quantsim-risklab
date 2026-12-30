
# QuantSim RiskLab

Projet de POOA — GM4, INSA Rouen Normandie.

QuantSim RiskLab est une application Java permettant de simuler
l'évolution d'un portefeuille financier par la méthode de Monte-Carlo
et d'en évaluer le risque.

Le projet repose sur un moteur de simulation séquentiel et parallèle,
une architecture client-serveur TCP et une interface graphique Swing.

## Fonctionnalités

- Configuration du portefeuille et des paramètres des actifs.
- Prise en compte des corrélations entre les actifs.
- Simulation par mouvement brownien géométrique (GBM).
- Schéma exact et schéma d'Euler-Maruyama.
- Exécution séquentielle ou parallèle.
- Reproductibilité des simulations grâce à une graine fixée.
- Calcul de la VaR et de l'Expected Shortfall à 95 % et 99 %.
- Visualisation de la distribution du P&L.
- Affichage des temps de calcul et de communication TCP.
- Tests de stress et export des résultats au format CSV en ligne
  de commande.
- Validation des données saisies et gestion des erreurs de connexion.

## Prérequis

- JDK 17 ou supérieur.
- Git.

Le projet n'utilise aucune bibliothèque externe.

## Compilation

Depuis la racine du dépôt, sous macOS ou Linux :

```bash
mkdir -p out/build

git ls-files -z -- '*.java' | \
  xargs -0 javac --release 17 -encoding UTF-8 -d out/build
```

## Lancement de l'application

L'application graphique nécessite deux terminaux.

### 1. Démarrer le serveur

```bash
java -cp out/build network.QuantServer
```

Le serveur écoute par défaut sur `127.0.0.1:5050`.

### 2. Démarrer le client graphique

Dans un second terminal :

```bash
java -cp out/build gui.QuantSimFrame
```

L'utilisateur peut alors configurer son portefeuille, modifier
la matrice de corrélation, choisir les paramètres de simulation
et lancer le calcul.

Les résultats sont accessibles dans l'onglet « Résultats ».

La dérive et la volatilité sont exprimées sous forme décimale
(par exemple, `0.20` pour 20 %). L'horizon est exprimé en années
et les montants en unités monétaires (u.m.).

Il est également possible d'utiliser un autre port en le passant
en argument au serveur et au client :

```bash
java -cp out/build network.QuantServer 5051
```

Dans un autre terminal :

```bash
java -cp out/build gui.QuantSimFrame 5051
```

## Utilisation en ligne de commande

Le moteur de simulation peut être utilisé indépendamment du serveur
et de l'interface graphique.

Simulation séquentielle avec le schéma EXACT :

```bash
java -cp out/build cli.QuantSimCli 20000 SEQUENTIAL EXACT
```

Simulation parallèle avec le schéma EXACT :

```bash
java -cp out/build cli.QuantSimCli 20000 PARALLEL EXACT
```

Simulation parallèle avec le schéma d'Euler-Maruyama :

```bash
java -cp out/build cli.QuantSimCli 20000 PARALLEL EULER_MARUYAMA
```

Les résultats sont enregistrés dans `results/demo/` :

- `pnl.csv` : P&L et pertes par scénario ;
- `risk.csv` : mesures de risque ;
- `sample_paths.csv` : exemples de trajectoires simulées ;
- `metadata.txt` : paramètres de la simulation.

Un client TCP en ligne de commande est également disponible.
Il nécessite un serveur actif sur le port indiqué :

```bash
java -cp out/build network.QuantClient 5050
```

## Organisation du projet

| Package | Rôle |
|---|---|
| `model` | États de marché, paramètres et résultats de simulation |
| `finance` | Actifs, positions, portefeuille, valorisation et P&L |
| `simulation` | Modèle stochastique, schémas numériques et moteurs Monte-Carlo |
| `risk` | Mesures de risque et tests de stress |
| `application` | Coordination des simulations |
| `network` | Communication TCP entre le client et le serveur |
| `gui` | Interface graphique Swing |
| `cli` | Exécution en ligne de commande et export CSV |
| `validation` | Tests, validation numérique et benchmarks |
| `util` | Fonctions utilitaires |

Le moteur de calcul est indépendant de l'interface graphique.
Le client Swing transmet les paramètres au serveur TCP, qui effectue
la simulation et renvoie les résultats.

```text
Client Swing / Client TCP
           |
           | TCP
           v
       QuantServer
           |
           v
    SimulationService
           |
           +-- simulation
           +-- finance
           +-- risk

QuantSimCli ------> SimulationService
```

## Convention de calcul du risque

Pour chaque scénario, on définit :

```text
P&L = Valeur terminale - Valeur initiale
Perte = -P&L
```

La VaR est estimée à partir de la distribution empirique des pertes.
L'Expected Shortfall correspond à la moyenne des pertes dans
la queue supérieure de cette distribution, avec une pondération
fractionnaire à la frontière du quantile.

Les seuils affichés sur l'histogramme du P&L correspondent donc
aux opposés des VaR.

## Tests et validation

### Tests fonctionnels du moteur

```bash
java -cp out/build validation.CoreChecks
```

Résultat obtenu :

```text
PASS: 106 core checks
```

### Validation numérique

```bash
java -cp out/build validation.NumericalValidation
```

Cette validation porte sur les moments théoriques du GBM,
la corrélation des log-rendements, les références analytiques
de VaR et d'Expected Shortfall, la convergence du schéma
d'Euler-Maruyama et les performances du calcul parallèle.

### Validation de la communication TCP

Démarrer le serveur :

```bash
java -cp out/build network.QuantServer 5051
```

Dans un second terminal :

```bash
mkdir -p results/validation

java -cp out/build validation.TcpValidation 5051 \
  > results/validation/tcp-final-check.csv
```

Ces tests permettent de vérifier l'égalité des résultats entre
le calcul direct et le calcul via TCP, la reproductibilité avec
1, 2 et 4 threads, le rejet de requêtes invalides et la reprise
du serveur après une requête incomplète.

Des tests manuels de l'interface graphique ont également été
réalisés, notamment pour vérifier la réactivité de l'application,
la gestion des erreurs et la conservation du dernier résultat
valide en cas d'interruption de la connexion.

## Contraintes et limites actuelles

Pour le client TCP et l'interface graphique :

| Paramètre | Valeurs autorisées |
|---|---|
| Nombre d'actifs | 1 à 16 |
| Nombre de scénarios | 1 à 2 000 000 |
| Nombre de pas | 1 à 4 096 |
| Nombre de threads | 1 à 8 |

Ces limites ne sont pas indépendantes. La charge de calcul est
également contrôlée en fonction du nombre de scénarios N,
du nombre de pas K et du nombre d'actifs d :

```text
N * K * d^2 <= 2 304 000 000
N * d <= 6 000 000
```

- Les quantités doivent être strictement positives dans le
  client TCP et l'interface graphique.
- La matrice de corrélation doit être définie positive et
  non quasi singulière.
- Le serveur fonctionne localement et traite les connexions
  successivement.
- Les délais de lecture TCP ne garantissent pas une durée
  maximale pour l'ensemble d'une simulation.
- La précision des estimations dépend notamment du nombre
  de scénarios et des hypothèses du modèle.

Les données utilisées dans les exemples sont fictives.

## Fichiers générés

Les répertoires `out/` et `results/` contiennent respectivement
les fichiers compilés et les résultats des simulations et
des validations.

Ils ne sont pas suivis par Git.
