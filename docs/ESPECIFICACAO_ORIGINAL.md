Quero que você desenvolva um aplicativo Android completo, instalável em APK, chamado **Guardião da Galeria**.

O objetivo do aplicativo é fazer **gestão inteligente de fotos, vídeos e documentos do celular**, com foco em limpeza segura, sem exclusão automática.

## Regra principal e obrigatória

O aplicativo **NUNCA deve excluir nenhum arquivo**.

Ele deve apenas:

1. analisar os arquivos;
2. classificar;
3. sugerir candidatos;
4. mover os arquivos escolhidos para uma pasta de quarentena chamada **Lixo**;
5. registrar o caminho original;
6. permitir recuperação posterior para o local original.

Mesmo que a IA tenha 100% de certeza, o app não pode apagar nenhum arquivo.

---

# FUNCIONAMENTO GERAL

Ao abrir o aplicativo pela primeira vez, ele deve pedir as permissões necessárias para acessar fotos, vídeos e arquivos do celular.

Depois disso, o usuário deve poder selecionar:

* quais pastas o aplicativo pode analisar;
* qual pasta será usada como **Lixo / Quarentena**.

A pasta Lixo não deve ficar dentro de armazenamento privado do aplicativo.

Ela deve ser uma pasta real no armazenamento do celular, por exemplo:

`Armazenamento interno/GuardiaoGaleria/Lixo`

Assim, mesmo que o aplicativo seja desinstalado, os arquivos continuam existindo.

---

# TELA PRINCIPAL

Criar uma tela principal bonita, moderna e simples com:

* botão **Analisar Galeria**
* botão **Pastas monitoradas**
* botão **Lixo**
* botão **Recuperação**
* botão **Histórico**
* botão **Configurações**

Mostrar também resumo como:

* total de arquivos analisados;
* espaço total ocupado;
* duplicados encontrados;
* screenshots;
* documentos;
* comprovantes;
* guias;
* fotos pessoais;
* fotos semelhantes;
* fotos possivelmente borradas;
* vídeos grandes;
* arquivos não classificados;
* espaço potencialmente liberável.

---

# CLASSIFICAÇÃO INTELIGENTE

O aplicativo deve analisar tudo localmente no aparelho sempre que possível.

Usar visão computacional, OCR e regras locais.

Classificações mínimas:

## Fotos pessoais

Detectar:

* presença de pessoas;
* rostos;
* fotos familiares;
* selfies;
* fotos de eventos;
* fotos reais de câmera.

Esses arquivos devem ser considerados de alto risco.

Quando houver rostos, o arquivo deve ser marcado como:

**PROTEGIDO**

Nunca marcar automaticamente como seguro para mover.

---

## Documentos

O OCR deve reconhecer textos e classificar documentos.

Exemplos:

* RG
* CPF
* CNH
* passaporte
* certidões
* documentos pessoais
* notas fiscais
* contratos
* receitas
* laudos
* documentos médicos
* boletos
* comprovantes
* faturas
* guias fiscais

Documentos pessoais devem ficar como:

**PROTEGIDO**

---

## Comprovantes bancários

Reconhecer palavras como:

* PIX
* transferência
* pagamento
* comprovante
* banco
* valor pago
* transação
* TED
* DOC

Classificar como:

**COMPROVANTE**

---

## Guias fiscais

Reconhecer:

* DARF
* DAS
* GNRE
* GPS
* DAE
* ISS
* ICMS
* IRRF
* INSS
* tributo
* arrecadação
* vencimento
* código de barras

Classificar como:

**GUIA**

---

# RELACIONAMENTO ENTRE DOCUMENTOS

Criar um motor de correlação.

Exemplo:

Uma imagem de DARF:

* valor: R$ 2.845,91
* vencimento: 20/07/2026

E outra imagem:

* comprovante bancário
* pagamento: R$ 2.845,91
* data: 18/07/2026

O aplicativo deve relacionar os dois arquivos.

Resultado:

**Provável guia paga — confiança 97%**

Critérios:

* mesmo valor;
* datas próximas;
* palavras-chave compatíveis;
* identificação de banco;
* código/documento quando disponível.

Mesmo quando uma guia estiver provavelmente paga, não mover automaticamente.

Apenas sugerir.

---

# DUPLICADOS

Detectar:

## duplicados exatos

Usar hash.

## duplicados visuais

Encontrar imagens iguais ou quase iguais mesmo quando:

* foram redimensionadas;
* reenviadas por WhatsApp;
* comprimidas;
* salvas novamente;
* possuem nomes diferentes.

Agrupar as imagens semelhantes.

Exemplo:

**15 fotos semelhantes**

Sugerir:

* manter as 2 melhores;
* revisar as outras 13.

Critérios de melhor foto:

* nitidez;
* resolução;
* olhos abertos;
* menos borrada;
* melhor enquadramento;
* menos compressão.

Nunca excluir as demais.

---

# SCREENSHOTS

Detectar screenshots por:

* pasta;
* metadados;
* nome;
* características visuais.

Separar por idade:

* últimos 30 dias;
* 30–90 dias;
* 3–6 meses;
* mais de 6 meses;
* mais de 1 ano.

---

# FOTOS BORRADAS OU RUINS

Detectar:

* desfoque;
* imagem quase preta;
* imagem totalmente branca;
* foto acidental;
* resolução muito baixa;
* fotos extremamente semelhantes em sequência.

Marcar como:

**CANDIDATO**

Nunca mover automaticamente.

---

# VÍDEOS

Analisar vídeos e mostrar:

* tamanho;
* duração;
* data;
* resolução.

Criar categorias:

* vídeos grandes;
* vídeos muito antigos;
* duplicados;
* downloads;
* vídeos enviados por WhatsApp.

---

# SISTEMA DE SEGURANÇA

Cada arquivo deve possuir um nível:

## PROTEGIDO

Exemplos:

* foto com pessoas;
* foto familiar;
* documento pessoal;
* foto importante;
* arquivo que a IA considera sensível.

## REVISAR

Exemplos:

* guia;
* comprovante;
* boleto;
* documento;
* imagem sem certeza suficiente.

## CANDIDATO

Exemplos:

* duplicado exato;
* screenshot muito antigo;
* foto borrada sem pessoas;
* arquivo temporário;
* imagem repetida.

---

# MODO LIXO

O usuário deve selecionar os arquivos.

Ao tocar:

**Enviar ao Lixo**

o aplicativo deve:

1. registrar o caminho original;
2. registrar data e hora;
3. registrar motivo da classificação;
4. registrar hash do arquivo;
5. mover fisicamente o arquivo para a pasta Lixo;
6. confirmar que a cópia/movimentação foi concluída;
7. somente depois remover o arquivo do local original.

A operação deve ser transacional e segura.

Se ocorrer qualquer erro durante a movimentação:

* não remover o arquivo original;
* cancelar a operação;
* avisar o usuário.

---

# HISTÓRICO

Criar banco de dados local.

Para cada item movido armazenar:

* ID;
* nome do arquivo;
* caminho original;
* caminho atual;
* data;
* tamanho;
* hash;
* classificação;
* motivo;
* confiança da IA;
* data de recuperação, caso ocorra.

---

# RECUPERAÇÃO

Criar tela:

**Recuperação**

Mostrar todos os arquivos que estão no Lixo.

Para cada arquivo mostrar:

* miniatura;
* nome;
* pasta original;
* data em que foi movido;
* motivo;
* tamanho.

Botão:

**Recuperar**

Ao recuperar:

1. devolver exatamente para o caminho original;
2. se a pasta original não existir, recriá-la;
3. se já existir um arquivo de mesmo nome, não sobrescrever;
4. criar nome alternativo;
5. registrar a recuperação no histórico.

Criar também:

**Recuperar selecionados**

---

# IMPORTANTE

O aplicativo não deve ter nenhum botão:

**Excluir**

ou:

**Esvaziar Lixo**

O usuário fará a exclusão manualmente pelo gerenciador de arquivos do Android.

---

# MODO SIMULAÇÃO

Criar um modo chamado:

**Simulação**

Neste modo o aplicativo não movimenta nenhum arquivo.

Ele mostra:

> "Se você aprovasse esta limpeza, 1.482 arquivos seriam enviados ao Lixo e aproximadamente 8,7 GB poderiam ser liberados."

Esse modo deve vir ativado por padrão na primeira utilização.

---

# APRENDIZADO COM O USUÁRIO

O aplicativo deve aprender preferências.

Exemplos de comandos do usuário:

* sempre proteger fotos como esta;
* isso é comprovante;
* isso é guia;
* isso é documento pessoal;
* isso pode ir para candidatos;
* nunca sugerir fotos desta pasta;
* sempre proteger esta pasta.

Persistir essas regras localmente.

---

# PASTAS PROTEGIDAS

Permitir cadastrar pastas como:

**Nunca analisar para limpeza**

Exemplos:

* documentos pessoais;
* trabalho;
* fotos dos filhos;
* fotos favoritas;
* pastas específicas.

---

# PESQUISA INTELIGENTE

Criar campo de busca em linguagem natural.

Exemplos:

* "mostrar comprovantes com mais de 6 meses"
* "mostrar screenshots de 2025"
* "encontrar guias DARF"
* "achar fotos borradas"
* "mostrar vídeos acima de 500 MB"
* "mostrar fotos duplicadas"
* "mostrar documentos pessoais"
* "mostrar fotos com pessoas"

A interpretação pode ser feita localmente com regras e filtros.

---

# PRIVACIDADE

Priorizar processamento 100% local.

Não enviar fotos ou documentos para servidores externos.

Não usar API da OpenAI ou serviços externos para analisar imagens.

Usar apenas modelos locais/on-device.

---

# TECNOLOGIA

Preferência:

* Kotlin
* Android Studio
* Jetpack Compose
* Room Database
* MediaStore
* Storage Access Framework
* ML Kit OCR on-device
* TensorFlow Lite / LiteRT se necessário
* OpenCV se necessário

Min SDK compatível com celulares Android atuais.

Evitar permissões excessivas.

---

# INTERFACE

Visual moderno, simples e profissional.

Tema claro e escuro.

Usar cards.

Exemplo da tela de resultado:

**Análise concluída**

* 11.428 arquivos
* 42,7 GB analisados

**Candidatos**

* 684 duplicados — 2,1 GB
* 421 fotos semelhantes — 1,4 GB
* 1.308 screenshots antigos — 3,7 GB
* 132 vídeos grandes — 18,6 GB
* 286 guias
* 397 comprovantes
* 4.891 fotos pessoais
* 409 não classificados

Cada categoria deve abrir uma tela com miniaturas.

---

# PRIMEIRA VERSÃO

Quero que você entregue uma versão funcional do aplicativo.

Não quero apenas:

* wireframe;
* mockup;
* explicação;
* arquitetura;
* pseudocódigo.

Quero o projeto Android completo.

Depois:

1. compile;
2. corrija erros de build;
3. gere APK;
4. valide que o APK foi realmente criado;
5. entregue o arquivo APK instalável.

Nome desejado:

`GuardiaoGaleria-v1.0.apk`

Também entregue o projeto-fonte em ZIP.

---

# REGRA DE DESENVOLVIMENTO

Não pare o trabalho para me fazer perguntas sobre pequenas decisões.

Quando houver uma decisão técnica razoável, escolha a opção mais segura.

Prioridades:

1. não perder arquivos;
2. não excluir nada;
3. recuperação confiável;
4. privacidade local;
5. boa classificação;
6. facilidade de uso;
7. performance.

Antes de considerar concluído, revise especialmente a lógica:

**ORIGINAL → LIXO → HISTÓRICO → RECUPERAÇÃO PARA O ORIGINAL**

Essa cadeia deve funcionar corretamente.

Comece agora pelo desenvolvimento do aplicativo e só considere a tarefa concluída quando houver um APK instalável ou quando houver uma limitação técnica real e comprovada do ambiente.
