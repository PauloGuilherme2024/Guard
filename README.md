# Guardião da Galeria

Aplicativo Android para análise local e organização segura de fotos, vídeos e documentos. O projeto foi desenhado em torno de uma regra inegociável: **o aplicativo não oferece exclusão de arquivos**.

## Segurança por desenho

- Modo **Simulação** ativado por padrão.
- Arquivos com rostos ou indícios de documentos pessoais ficam **PROTEGIDOS**.
- Nenhum item protegido pode ser selecionado para movimentação.
- O envio ao Lixo é manual e usa a sequência `copiar → verificar tamanho e SHA-256 → remover a origem`.
- Se a verificação falhar, a cópia incompleta é cancelada e o original permanece intacto.
- A recuperação usa a mesma verificação antes de concluir o retorno.
- Não existe botão **Excluir** ou **Esvaziar Lixo**.
- A quarentena é uma pasta real escolhida pelo usuário via Storage Access Framework.

## Funcionalidades da v1.2

- seleção de pasta monitorada e pasta externa de quarentena;
- varredura recursiva com armazenamento local em Room;
- OCR on-device com ML Kit;
- detecção local de rostos;
- classificação de documentos pessoais, comprovantes, guias fiscais e screenshots;
- duplicados exatos por SHA-256;
- imagens semelhantes por dHash e distância de Hamming;
- heurística local para fotos de baixa qualidade;
- metadados de vídeos (tamanho, duração e resolução);
- correlação inicial entre guia e comprovante por valor reconhecido;
- busca em linguagem natural baseada em regras locais;
- seleção manual, simulação, quarentena, histórico e recuperação;
- dashboard investigativo: cada indicador abre os arquivos daquela categoria;
- ficha detalhada por arquivo com pré-visualização, abertura no aplicativo adequado, justificativa, confiança, OCR, caminho e hashes;
- carrossel Anterior/Próximo na ficha, preservando a posição da lista ao retornar;
- pasta configurável para logs de erro datados, com diagnóstico de teste;
- análise resiliente de imagens grandes com carregamento reduzido e isolamento de falhas por arquivo;
- títulos rápidos de decisão, como `CÓPIA IDÊNTICA`, `MUITO PARECIDA` e `POSSÍVEL DESCARTE`;
- filtros combináveis por classificação, nível de segurança, tipo, extensão, pasta, tamanho mínimo/máximo e idade;
- filtros rápidos para imagens, vídeos, PDFs, APKs, documentos, compactados e áudios;
- ordenação por tamanho, data ou nome;
- seleção e desmarcação em massa somente sobre o resultado filtrado, sempre ignorando itens protegidos;
- correção manual do nível de segurança pelo usuário;
- tema compatível com modo claro e escuro do sistema.

## Privacidade

Fotos e documentos não são enviados a servidores. OCR e detecção visual usam modelos on-device. O aplicativo não usa OpenAI nem APIs externas para analisar conteúdo pessoal.

## Compilação

Requisitos: JDK 17, Android SDK 35 e Gradle 8.9.

```bash
gradle testDebugUnitTest assembleDebug
```

O workflow `build-android.yml` executa os testes, compila o APK e publica o artefato `GuardiaoGaleria-v1.2` em cada push para `main` e em pull requests.

O GitHub Actions mantém a chave de desenvolvimento no cache privado do workflow para estabilizar a assinatura dos APKs de teste sem publicar credenciais no repositório. Uma futura versão de produção deverá usar uma chave própria da Play Store.

## Estado da primeira versão

Esta é uma primeira versão funcional e auditável. As classificações são sugestões locais e conservadoras. A correlação documental utiliza valor reconhecido por OCR; datas, identificadores bancários e códigos de documentos são a evolução planejada para aumentar a precisão sem reduzir a proteção.

Consulte [docs/SEGURANCA.md](docs/SEGURANCA.md) para a cadeia transacional e as garantias de falha segura.
