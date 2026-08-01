# EGWallet Backend — Spring Boot 4.0.7

Application de gestion financière personnelle pour l'Afrique francophone.

## Prérequis
- Java 21
- PostgreSQL 15+
- Maven 3.9+

## Configuration

Créer un fichier `.env` ou définir les variables d'environnement :

```
DB_URL=jdbc:postgresql://localhost:5432/egwallet
DB_USERNAME=postgres
DB_PASSWORD=votre_mot_de_passe
JWT_SECRET=votre_secret_minimum_32_caracteres
MAIL_USERNAME=votre_email@gmail.com
MAIL_PASSWORD=votre_app_password
FIREBASE_ENABLED=false
CAMPAY_TOKEN=votre_token_campay
NOTCHPAY_PUBLIC_KEY=votre_cle_publique
NOTCHPAY_SECRET_KEY=votre_cle_secrete
```

## Lancement

```bash
# Créer la base de données
createdb egwallet

# Lancer l'application (Flyway applique les migrations automatiquement)
mvn spring-boot:run
```

## Structure des modules

| Module | Description |
|--------|-------------|
| auth | Authentification JWT + OTP email |
| user | Profil utilisateur + FCM tokens |
| account | Comptes financiers |
| category | Catégories globales + personnalisées |
| transaction | Revenus, dépenses, transferts |
| budget | Budgets par catégorie avec alertes |
| goal | Objectifs d'épargne + contributions |
| debt | Dettes et remboursements |
| notification | Notifications in-app + push FCM |
| subscription | Plans FREE/PREMIUM + paiements Mobile Money |
| statistics | Agrégats et graphiques |
| export | Export CSV/PDF |
| scheduler | Jobs automatiques (bilans, rappels) |

## Base URL

- Développement : `http://localhost:8080/api/v1`
- Emulateur Android : `http://10.0.2.2:8080/api/v1`

## Authentification

Toutes les routes (sauf `/auth/**` et `/webhooks/**`) nécessitent :
```
Authorization: Bearer <access_token>
```

## Notes

- La migration SQL V1 insère automatiquement 19 catégories globales
- L'abonnement FREE est créé automatiquement à l'inscription
- Les transferts inter-comptes créent 2 transactions atomiques
- Les bilans hebdo/mensuel sont envoyés automatiquement par le scheduler
