# ⚽ Ultimate Football Arena 11v11

A 2D, 11-versus-11 football simulation game built with Java Swing and Java 2D Graphics. The project demonstrates player movement, AI-controlled teams, ball physics, passing, shooting, goalkeeper saves, match timing, statistics, and sound effects.

## Features

- 11 players on each team (Blue FC and Red FC)
- Keyboard-controlled Blue FC player
- AI-controlled teammates and opponents
- Player switching
- Passing and shooting mechanics
- Goalkeeper automatic saves
- Ball movement, bouncing, friction, and simple height physics
- Scoreboard and match timer
- Possession, shots, and passes statistics
- Sound effects for kicks, saves, bounces, goals, and the whistle
- Restartable matches

## Controls

| Key | Action |
| --- | --- |
| `W` / `A` / `S` / `D` | Move the selected Blue FC player |
| `1`–`9` | Select Blue FC players 1–9 |
| `0` | Select Blue FC player 10 |
| `TAB` | Cycle through Blue FC players |
| `Q` | Pass to a teammate |
| `SPACE` | Shoot |
| `R` | Restart the match |

**Note:** The current number-key controls select players 1–10. Player 11 can be reached using `TAB`.

## Requirements

- Java Development Kit (JDK) installed
- A desktop environment that supports Java Swing

The game uses Java's standard libraries; no third-party dependencies are required.

## Run the Game

1. Clone or download this repository.
2. Open a terminal in the project directory.
3. Compile the source file:

   ```bash
   javac FootballGame.java
   ```

4. Run the game:

   ```bash
   java FootballGame
   ```

## Technologies Used

- Java
- Java Swing
- Java AWT
- Java 2D Graphics
- Java Sound API
- Object-oriented programming

## Project Structure

```text
Ultimate-Football-Arena/
├── FootballGame.java
├── README.md
├── .gitignore
└── screenshots/
    └── Add-your-game-screenshots-here
```

## Learning Outcomes

This project provides practice with:

- Classes, objects, arrays, and encapsulation
- Keyboard input and event handling
- Timer-driven game loops
- Rendering graphics with `Graphics2D`
- Basic movement and ball physics
- Simple AI movement and decision-making
- Audio playback using the Java Sound API

## Future Improvements

Possible next steps include:

- More detailed player animations
- Improved AI tactics and formations
- Difficulty settings
- Multiplayer support
- More stadium and match presentation options

## Author

Developed as a Java game-development project.

If you find the project useful, feel free to explore the code and share feedback.
