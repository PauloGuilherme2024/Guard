# Histórico de versões

## 1.2

- Corrigida a queda durante a análise de imagens grandes: a classificação passa a usar bitmap amostrado e memória reduzida.
- Uma falha em um arquivo agora é registrada e isolada, permitindo que a análise continue nos demais itens.
- Adicionada pasta configurável para logs de erro com data, hora, contexto, aparelho e stack trace.
- Adicionado log de teste para confirmar que a pasta escolhida permite gravação.
- Abertura externa de arquivos passou a conceder permissão também ao seletor de aplicativos e registrar falhas.
- Adicionado carrossel Anterior/Próximo na ficha de investigação.
- A lista de resultados volta à mesma posição depois de fechar uma ficha.
- Versão Android atualizada para 1.2 (versionCode 3).

## 1.1

- Dashboard passou a ser clicável e investigativo.
- Adicionada ficha completa do arquivo com pré-visualização e abertura externa.
- Motivo da classificação ganhou título curto e explicação detalhada.
- Adicionados filtros combináveis por categoria, segurança, tipo, extensão, pasta, tamanho e idade.
- Adicionadas ordenações por tamanho, data e nome.
- Adicionada seleção em massa somente sobre os itens filtrados e não protegidos.
- Usuário pode corrigir manualmente o nível para PROTEGIDO, REVISAR ou CANDIDATO.
- Versão Android atualizada para 1.1 (versionCode 2).
- Workflow preparado para manter a assinatura de desenvolvimento em cache privado, sem publicar a chave no repositório.

## 1.0

- Primeira versão funcional com análise local, OCR, detecção de rostos, duplicados, quarentena transacional, histórico e recuperação.
