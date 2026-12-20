# Coffee Task

Run `.\gradlew.bat run` to open the interactive CLI. Press Tab to complete commands, task IDs, and list filter options. Commands are highlighted as you type.

The appearance settings are read from `~/.coffeetask/config.json`; copy `config.example.json` there to customize the prompt label and colors. Pass `--config <path>` to use another config file. Colors accept `#RRGGBB` values or ANSI names such as `cyan` and `bright-green`. Missing settings use built-in defaults, while invalid fields or colors are reported as errors.

Example:

```powershell
.\gradlew.bat run --args="--config .\config.example.json"
```
