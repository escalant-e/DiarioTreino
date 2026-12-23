# Prompt para o Gemini no Android Studio (modo Agent)

## Como usar

1. No Android Studio: **New Project → Empty Activity**. Nome: `DiarioTreino`. Linguagem: Kotlin. Minimum SDK: API 26.
2. Abre o painel do **Gemini** e troca para o modo **Agent**.
3. Cola o bloco "PROMPT PRINCIPAL" abaixo.
4. Pede uma fase por vez: "Faz a Fase 1". Quando ela compilar e rodar, pede "Faz a Fase 2", e assim por diante. Pedir tudo de uma vez costuma dar erro de build.
5. Para testar no celular: ativa a **Depuração USB** nas Opções do desenvolvedor, conecta o cabo e clica em Run ▶.
   Para gerar o APK: **Build → Build APK(s)**.

---

## PROMPT PRINCIPAL

Quero que tu construa um app Android nativo de registro de treino de academia e medidas corporais, para uso pessoal. Interface toda em português do Brasil.

### Stack obrigatória
- Kotlin + Jetpack Compose + Material 3 (suporte a tema claro e escuro, cor de destaque vermelha #D0142C)
- Room para banco de dados local, tudo offline, sem login e sem internet
- Arquitetura simples: ViewModel + Repository + Room, com StateFlow
- Navigation Compose com barra de navegação inferior de 5 abas
- Sem bibliotecas de gráfico externas: desenha os gráficos de linha com Canvas do Compose
- Use o Version Catalog (libs.versions.toml) que o projeto já tem e mantenha o projeto compilando a cada fase

### Modelo de dados (Room)
- **Plan** (ficha): id, nome (ex.: "Treino A"), ordem
- **PlanExercise**: id, planId, nome, meta (texto livre, ex.: "4x8-10"), ordem
- **Session** (treino realizado): id, data (LocalDate), planId, nomeDoPlano, aqueceuPunhos (Boolean), observacao, criadoEm (timestamp)
- **SessionSet**: id, sessionId, nomeExercicio, ordemExercicio, numeroSerie, cargaKg (Double?), reps (Int?)
- **Measurement**: id, data, peso, gorduraPct, braco, peito, ombros, cintura, abdomen, quadril, coxa, panturrilha (todos Double?, em kg, % ou cm)
- **Settings** (DataStore): metaSemanal (Int, padrão 5)

O histórico de um exercício é identificado pelo **nome**, comparado sem diferenciar maiúsculas e minúsculas e ignorando espaços nas pontas, para o histórico continuar mesmo se eu mudar a ficha.

### Abas

**1. Treinar**
- Se não houver fichas: mensagem "Monta tua ficha primeiro" com dois botões, "Criar minha ficha" (vai para a aba Fichas) e "Usar modelo A/B/C" (cria o modelo descrito no fim).
- Se não houver treino em andamento: lista as fichas como cartões grandes e destaca a próxima da sequência, que é a seguinte à do último treino salvo (A→B→C→A). Abaixo, um bloco "X de Y treinos nesta semana", com 7 bolinhas S T Q Q S S D (semana começando na segunda) e os dias treinados preenchidos.
- Ao tocar numa ficha, começa um treino em andamento:
  - Data editável (padrão hoje) e o checkbox "Aqueci e alonguei os punhos".
  - Um cartão por exercício, com nome, meta e a linha "Última vez (dd/MM): 40×10 · 40×9 · 37,5×8", vinda do último treino que teve esse exercício.
  - Cada série é uma linha: número, campo kg (teclado decimal, aceita vírgula), campo reps (teclado numérico) e botão × para remover. O placeholder de cada campo mostra o valor da mesma série no último treino.
  - Botão "Repetir última", que preenche os campos vazios com os valores do último treino.
  - Botão "+ Série", que copia os valores da série anterior.
  - Quantidade inicial de séries: a mesma do último treino; se não houver, o número antes do "x" na meta; se não der para ler, 3.
  - Campo para adicionar um exercício avulso e campo de observações.
  - Barra fixa no topo com timer de descanso (1:00, 1:30, 2:00) e contagem regressiva. No fim, o celular vibra e aparece uma notificação. O timer precisa continuar se a tela apagar: usa um Foreground Service ou AlarmManager.
  - "Finalizar e salvar": salva só as séries com kg ou reps preenchidos. "Descartar" pede confirmação.
  - O treino em andamento sobrevive se o app for fechado: persiste o rascunho no Room ou no DataStore.

**2. Histórico**
- O mesmo bloco da semana atual.
- Gráfico de barras das últimas 8 semanas (dias treinados por semana), com as barras em vermelho quando a meta foi batida.
- Lista de treinos (mais recente primeiro): data, nome da ficha, nº de exercícios e volume total (soma de kg × reps). Toca para expandir as séries. Tem opção de excluir, com confirmação.

**3. Evolução**
- Seletor de exercício, com todos os que já têm carga registrada.
- Três números: carga máxima, 1RM estimado (fórmula de Epley: carga × (1 + reps/30), a melhor série de todas) e a variação da carga máxima desde o primeiro registro.
- Gráfico de linha com a maior carga de cada treino ao longo do tempo (eixo X por data).
- Lista dos treinos desse exercício com as séries.

**4. Medidas**
- Formulário "Nova medição": data, peso, % gordura e as 8 circunferências. Todos os campos são opcionais, mas pelo menos um precisa estar preenchido.
- Cartões com a última medição e, em cada medida, a variação desde a primeira vez que ela foi registrada (ex.: "−2,4 desde 12/12").
- Seletor de medida e gráfico de linha da evolução.
- Histórico de medições com opção de excluir.

**5. Fichas**
- Editar fichas: nome, exercícios (nome + meta), adicionar, remover e reordenar exercícios. Salva automaticamente.
- Adicionar uma nova ficha (nome padrão "Treino D", "Treino E"...) e excluir ficha, com confirmação.
- Campo da meta semanal (1 a 7).
- Backup: "Exportar backup" gera um JSON com todos os dados e abre o compartilhamento do Android (Intent ACTION_SEND ou salvar via SAF). "Importar backup" lê um JSON escolhido pelo usuário e mescla os dados por id.

### Modelo A/B/C (só quando eu pedir pelo botão)
- Treino A: Supino reto 4x8-10; Supino inclinado com halteres 3x10; Desenvolvimento com halteres 3x10; Elevação lateral 3x12-15; Tríceps na polia 3x12
- Treino B: Puxada frente 4x8-10; Remada curvada 3x10; Remada baixa 3x10-12; Rosca martelo 3x10; Face pull 3x15
- Treino C: Agachamento livre 4x6-8; Leg press 3x10-12; Cadeira extensora 3x12; Mesa flexora 3x12; Panturrilha em pé 4x12-15

### Qualidade
- Alvos de toque de pelo menos 48dp e textos legíveis, porque vou usar na academia com uma mão só.
- Datas no formato dd/MM/yy e números com vírgula decimal (Locale pt-BR).
- Nada de dados de exemplo inseridos automaticamente.
- Ícone simples de haltere.

### Fases (faz uma por vez e me avisa quando terminar cada uma)
1. Room (entidades, DAOs, banco), repository, navegação com as 5 abas vazias e a aba **Fichas** completa (sem o backup).
2. Aba **Treinar** completa, sem o timer.
3. Abas **Histórico** e **Evolução**, com os gráficos em Canvas.
4. Aba **Medidas**.
5. Timer de descanso com vibração e notificação, persistência do rascunho, backup exportar/importar e ícone.

Ao final de cada fase, confirma que o projeto compila e me diz o que testar.
