# Gerenciador Financeiro

Aplicação web para controlar as finanças pessoais mês a mês: receitas, despesas, orçamentos, metas e cofrinhos que rendem um percentual do CDI.

O backend é uma API REST em Java com Spring Boot, e o frontend é feito em React com TypeScript.

![Visão geral do mês, com renda gasta, entradas, saídas e gráfico dos últimos seis meses](docs/images/visao-geral.webp)

| Cofrinhos | Orçamentos |
|---|---|
| ![Cofrinhos, com valor guardado e rendimento](docs/images/cofrinhos.webp) | ![Orçamentos, com limite e gasto por categoria](docs/images/orcamentos.webp) |

As imagens usam dados fictícios.

## Funcionalidades

- **Visão geral:** quanto da renda já foi gasto, saldo do mês, gastos por categoria e histórico.
- **Transações:** lançamentos avulsos, parcelados ou fixos, com exportação em CSV.
- **Orçamentos:** limite mensal por categoria, com opção de copiar os do mês anterior.
- **Cofrinhos:** rendimento diário calculado com a taxa do CDI da API do Banco Central. Se a API não responder, a aplicação usa uma taxa estimada.
- **Metas, categorias e contas:** cadastro e acompanhamento.

O uso é individual: a aplicação ainda não tem login.

## Tecnologias

- **Backend:** Java 17, Spring Boot 3.3, Spring Data JPA, Bean Validation e Lombok
- **Banco de dados:** PostgreSQL 16 no Docker e H2 em memória para desenvolvimento e testes
- **Frontend:** React 19, TypeScript, Vite, React Router e Recharts
- **Testes:** JUnit e MockMvc
- **Infraestrutura:** Docker Compose e Nginx

## Como rodar

### Com Docker

```bash
cp .env.example .env
docker compose up -d --build
```

Acesse http://localhost. Se a porta 80 estiver ocupada, mude `FRONTEND_PORT` no `.env`. Troque também a senha de exemplo do banco se for usar a aplicação fora da sua máquina.

### Sem Docker

É preciso ter o Java 17 e o Node.js 22 instalados. Os dados ficam em memória e são perdidos quando a API para.

```bash
sh mvnw spring-boot:run
```

No PowerShell ou no CMD, use `.\mvnw.cmd` no lugar de `sh mvnw`.

Em outro terminal:

```bash
cd frontend
npm install
npm run dev
```

Acesse http://localhost:5173. A API responde em http://localhost:3000.

## Testes

```bash
sh mvnw test
```

## Estrutura

```
src/main/java/.../
  controllers/      rotas da API
  services/         regras de negócio
  repositories/     acesso ao banco
  domain/           entidades
  dto/              dados de entrada e saída
  exceptions/       tratamento de erros
frontend/src/
  api/              chamadas à API
  components/       componentes reutilizáveis
  lib/              funções e hooks
  pages/            telas
```

## Autor

Eduardo Parize: [GitHub](https://github.com/EduParize) e [LinkedIn](https://linkedin.com/in/eduardoparize)
