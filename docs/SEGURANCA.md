# Modelo de segurança

## ORIGINAL → LIXO → HISTÓRICO

1. O usuário seleciona explicitamente um item que não esteja marcado como `PROTEGIDO`.
2. O aplicativo cria um arquivo com nome único na pasta Lixo escolhida pelo usuário.
3. Copia todos os bytes para o destino.
4. Calcula SHA-256 e tamanho do destino.
5. Só prossegue se tamanho e hash forem idênticos aos da origem.
6. Remove a entrada original como etapa final da movimentação.
7. Registra origem, destino, tamanho, hash, classificação, motivo, confiança e horário no Room.

Qualquer exceção antes da etapa 6 cancela a cópia incompleta. Se a remoção da origem falhar, a cópia de destino é removida e a operação é relatada como falha. O original permanece preservado.

## LIXO → ORIGINAL → HISTÓRICO

1. O usuário toca em `Recuperar`.
2. A estrutura de pastas original é recriada quando necessário.
3. Um nome alternativo é usado se já houver arquivo com o mesmo nome.
4. O conteúdo é copiado para o local de recuperação.
5. Tamanho e SHA-256 são verificados.
6. Só depois da verificação a cópia da quarentena é removida.
7. O histórico recebe horário e URI de recuperação.

## Limites deliberados

- O app não possui operação de exclusão definitiva.
- O modo Simulação vem ativado na primeira execução.
- Arquivos com pessoas e documentos pessoais são bloqueados para envio ao Lixo.
- Classificações automáticas nunca iniciam movimentação.

