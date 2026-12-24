# NovaMinigames

## Compilar
`mvn package` (JDK 17+). O jar fica em `target/`.
Sem Java no PC: envia a pasta para um repositório GitHub e descarrega o jar no separador Actions.

## Criar uma arena
1. `/mg criar tntrun Grande`
2. `/mg definir pos1` e `pos2` (cantos da área)
3. `/mg definir spawn lobby`, `spawn jogo` (repetir para vários), `spawn espectador`, `spawn saida`
4. Extras: Parkour `definir meta pos1` e `meta pos2`, `definir ponto` · Hide and Seek `definir spawn procuradores` e `definir bloco`
   (com um bloco na mão adiciona-o; de mão vazia abre o menu)
5. `/mg guardar`, depois `/mg iniciar tntrun Grande` e, se quiseres forçar, `/mg comecar`

TNT Run: só a largura e o comprimento de pos1/pos2 contam; as camadas de TNT são detetadas sozinhas.
Spawns de jogo: repete `/mg definir spawn jogo` em cada sítio (`spawn jogo limpar` apaga todos).
Tipos: tntrun, tnttag, sumo, murder, hideseek, parkour, topkiller, blockparty, battleroyale.
Block Party: faz o chão em bedrock e marca pos1/pos2 nos cantos desse chão.

## Ficheiros
config.yml (regras, recompensas, sons), lang/pt.yml e lang/en.yml (mensagens),
arenas/*.yml (uma por arena; a secção `settings` substitui qualquer valor do jogo).

## Lista de testes recomendada
- Cada jogo com o mínimo de jogadores, do início ao fim
- Sair do servidor a meio e voltar (inventário restaurado)
- Matar o processo do servidor durante TNT Run e Block Party e reiniciar (mapa restaurado)
- Dialogs e ícones numa versão 1.21.9+ e menu de baú numa 1.20.x
