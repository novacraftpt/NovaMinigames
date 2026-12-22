# NovaMinigames

## Compilar
`mvn package` (JDK 17+). O jar fica em `target/`.
Sem Java no PC: envia a pasta para um repositório GitHub e descarrega o jar no separador Actions.

## Criar uma arena
1. `/mg create tntrun Grande`  (aparece como "TNT Run - Grande")
2. `/mg set pos1` e `/mg set pos2` (inclui o espaço por cima e, se houver, a lava por baixo)
3. `/mg set spawn lobby`, `spawn game` (repetir para vários), `spawn spectator`, `spawn exit`
4. Extras: Parkour `set finish`, `set checkpoint` (por ordem) · Murder `set coin` · Hide and Seek `set spawn seekers` (sala fechada)
5. `/mg save`, depois `/mg start tntrun Grande`

Tipos: tntrun, tnttag, sumo, murder, hideseek, parkour, topkiller, blockparty.
Block Party: constrói o chão com as lãs definidas em `config.yml`.
Para limpar listas: `/mg set checkpoint clear`, `set coin clear`, `set spawn game clear`.

## Ficheiros
config.yml (regras, recompensas, sons), lang/pt.yml e lang/en.yml (mensagens),
arenas/*.yml (uma por arena; a secção `settings` substitui qualquer valor do jogo).

## Lista de testes recomendada
- Cada jogo com o mínimo de jogadores, do início ao fim
- Sair do servidor a meio e voltar (inventário restaurado)
- Matar o processo do servidor durante TNT Run e reiniciar (mapa restaurado)
- Dialogs e ícones numa versão 1.21.9+ e menu de baú numa 1.20.x
