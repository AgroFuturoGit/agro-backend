# 🚢 Deploy em Produção — Backend

Sobe PostgreSQL + Spring Boot em containers. O frontend é deployado de forma independente no próprio repositório [agro-frontend](../agro-frontend).

Para o fluxo de **desenvolvimento** (só DB em Docker), ver [README.md](README.md).

---

## Visão geral

| Serviço | Imagem | Porta exposta |
|---|---|---|
| `db` | `postgres:17-alpine` | só rede interna |
| `backend` | build de [Dockerfile](Dockerfile) | `8080` |

Backend conecta no DB via DNS interno `db:5432`. Healthcheck via Actuator na porta interna `9090`.

---

## Pré-requisitos

- **Docker** ≥ 24 e **Docker Compose v2**

---

## 1. Configurar variáveis de ambiente

```bash
cp .env.example .env.prod
chmod 600 .env.prod
```

Editar `.env.prod` com valores reais:

```bash
DB_NAME=agro_backend
DB_USER=agro_prod
DB_PASSWORD=<senha-forte>
JWT_SECRET=<mínimo-32-chars — gerar com: openssl rand -base64 48>

# URL do frontend (usada pra liberar CORS no backend)
PUBLIC_FRONTEND_URL=https://app.seu-dominio.com
```

---

## 2. Build e subida

```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
```

Verificar:

```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml ps
# db (healthy), backend (healthy)

curl http://localhost:8080/auth/login   # deve retornar 405 ou 400
```

---

## 3. Ver logs

```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml logs -f
docker compose --env-file .env.prod -f docker-compose.prod.yml logs --tail=200 backend
```

---

## 4. Atualizar para nova versão

```bash
git pull
docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
```

Flyway aplica migrations novas automaticamente no startup.

---

## 5. Backup do banco

```bash
docker compose -f docker-compose.prod.yml exec -T db \
  pg_dump -U "$DB_USER" "$DB_NAME" | gzip > backup-$(date +%Y%m%d).sql.gz
```

Restaurar:

```bash
gunzip -c backup-AAAAMMDD.sql.gz | docker compose -f docker-compose.prod.yml exec -T db \
  psql -U "$DB_USER" -d "$DB_NAME"
```

---

## 6. Parar

```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml down       # mantém dados
docker compose --env-file .env.prod -f docker-compose.prod.yml down -v    # apaga banco (cuidado!)
```

---

## Deploy em Nuvem (Vercel + Render + Neon)

Alternativa gratuita sem servidor próprio, mantendo o frontend na **Vercel**, o backend Spring Boot em container **Docker no Render (Free)** e o PostgreSQL 17 no **Neon (Free)**.

### 1. Neon (PostgreSQL 17)

1. Crie um projeto no **Neon** usando PostgreSQL 17 na mesma região do serviço no Render (ex.: `US East (N. Virginia)` ou `US East (Ohio)`).
2. Copie a connection string **Direct** (atenção: **não** use a URL com `-pooler` no host). O **Flyway** e o `pg_try_advisory_lock` do job `RefreshOrgHarvestSummaryJob` usam locks de sessão incompatíveis com o modo transacional do PgBouncer (`-pooler`).
3. Converta para o formato JDBC exigido pelo Spring Boot:
   ```text
   jdbc:postgresql://<host-direct-do-neon>/<nome-do-banco>?sslmode=require
   ```

### 2. Render (Web Service → Docker)

1. Crie um **Web Service** conectado ao repositório `agro-backend`.
2. Em **Language / Runtime**, selecione **Docker** (usa o `Dockerfile` da raiz).
3. Em **Instance Type**, escolha **Free** (512 MB RAM — o `Dockerfile` já limita o heap com `-XX:MaxRAMPercentage=60`).
4. Em **Health Check Path**, informe:
   ```text
   /actuator/health
   ```
   *(A aplicação escuta em `${PORT:8080}` e mantém o Actuator na mesma porta HTTP quando `MANAGEMENT_SERVER_PORT` não é fixado.)*
5. Cadastre as **Environment Variables** abaixo:

| Variável | Valor recomendado | Observação |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host-direct>/<db>?sslmode=require` | Sem `-pooler` |
| `DB_USER` | usuário do Neon | — |
| `DB_PASSWORD` | senha do Neon | — |
| `JWT_SECRET` | chave aleatória (mín. 32 caracteres) | Gerar com `openssl rand -base64 48` |
| `APP_CORS_ALLOWED_ORIGINS` | `https://seu-app.vercel.app` | Pode incluir `https://*.vercel.app` para previews |
| `APP_ANALYTICS_REFRESH_ENABLED` | `false` *(opcional)* | A view `mv_org_harvest_summary` já atualiza sob demanda (~2s após alterações); desligar o timer periódico permite ao Neon hibernar sem uso |
| `APP_ANALYTICS_REFRESH_INTERVAL_MS` | `1800000` | Caso mantenha o timer periódico ativo como *fallback* (30 min) |
| `APP_SEED_ADMIN_ENABLED` | `true` apenas no **1º deploy** | Trocar para `false` após o primeiro login |
| `APP_SEED_ADMIN_EMAIL` | e-mail do admin inicial | Usado somente no 1º deploy |
| `APP_SEED_ADMIN_PASSWORD` | senha forte (diferente de `12345678`) | Em `prod`, a senha padrão fraca é bloqueada |

> **Nota sobre o plano Free do Render:** após ~15 minutos sem acesso, o container entra em hibernação; a primeira requisição depois disso leva cerca de 30 a 60 segundos (*cold start* da JVM + Flyway).

### 3. Vercel (Frontend)

1. No projeto `agro-frontend` na **Vercel**, configure a variável de ambiente da URL da API apontando para `https://<seu-servico>.onrender.com`.
2. Após finalizar o deploy e obter a URL definitiva da Vercel, confirme se ela está listada em `APP_CORS_ALLOWED_ORIGINS` no painel do Render.
