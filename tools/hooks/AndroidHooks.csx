// What the game needs on Android:
// - it tells the app what it is doing and which buttons its own prompts name, so that only those are shown;
// - it reads controllers by Android's button numbers. The game is built for Windows, where A is number 12, not 0;
// - it splits its table of texts with the engine's own function. The game's loop walks each line from the start for
//   every character, some 3 billion steps, and Android closes the app before that is done;
// - it takes the boxers in obr_boxers.json, if there are any, into the custom boxers once.
//   Only from the menu on: saved earlier, the settings are incomplete and the next start fails on them.
// The picture for the app's icon comes from the game too: Windows only has GameMaker's own logo.
// Run by tools/prepare_game.py with UndertaleModCli, on a copy of data.win, with or without mods.
using System;
using System.IO;
using System.Linq;
using ImageMagick;
using UndertaleModLib.Compiler;
using UndertaleModLib.Util;

EnsureDataLoaded();

const string Step = "gml_Object_oInput_Step_0";
if (Data.Code.ByName(Step) == null) throw new Exception("oInput has no step event in this build");
if (Data.Scripts.ByName("ObrModeTick") != null) throw new Exception("the Android hooks are already in this data.win");

string[] wanted = { "oTransition", "oPauseMenu", "oPauseMenuTraining", "oDialogBoxGUI", "oDialogBox", "oCornerMiniGame",
    "oSpeedBag", "oSpeedBagMash", "oHeavyBag", "oHeavyBagCombo", "oSkiprope", "oTreadmill", "oControl",
    "oControlTutorial", "oWoodBlock", "oWheelbarrow", "oBoat", "oSplash", "oInit", "oMenu", "oSodaGun", "oCapper", "oTread" };
var missing = wanted.Where(n => Data.GameObjects.ByName(n) == null).ToList();
if (missing.Count > 0) throw new Exception("not in this build: " + string.Join(", ", missing));

string script = @"
function ObrMode()
{
    if (instance_exists(oTransition))
        return ""none"";
    if (room == rm_init || room == rm_intro || instance_exists(oSplash))
        return instance_exists(oMenu) ? ""menu"" : ""start"";
    if (instance_exists(oPauseMenu) || instance_exists(oPauseMenuTraining))
        return ""menu"";
    if (instance_exists(oCornerMiniGame))
        return ""corner"";
    if (instance_exists(oControlTutorial))
        return ""fight"";
    if (instance_exists(oDialogBoxGUI) || instance_exists(oDialogBox) || instance_exists(oTreadmill))
        return ""tap"";
    if (instance_exists(oSpeedBag) || instance_exists(oSpeedBagMash) || instance_exists(oHeavyBag))
        return ""punch"";
    if (instance_exists(oSkiprope) || instance_exists(oWoodBlock))
        return ""timing"";
    if (instance_exists(oWheelbarrow) || instance_exists(oBoat))
        return ""walk"";
    if (instance_exists(oSodaGun) || instance_exists(oCapper) || instance_exists(oTread))
        return ""line"";
    if (instance_exists(oControl))
        return (oControl.state == 16) ? ""start"" : ""fight"";
    if (instance_exists(oHeavyBagCombo))
        return ""fight"";
    return ""menu"";
}

function ObrPrompt(arg0)
{
    if (is_real(arg0))
    {
        if (arg0 == 11)
            arg0 = ""buttonL2"";
        else if (arg0 == 12)
            arg0 = ""buttonR2"";
        else
            exit;
    }
    if (!variable_global_exists(""obrSeen""))
        global.obrSeen = {};
    variable_struct_set(global.obrSeen, arg0, current_time);
}

function ObrModeTick()
{
    static _verbs = [""accept"", ""cancel"", ""action"", ""special"", ""start"", ""buttonL1"", ""buttonR1"", ""buttonL2"", ""buttonR2"", ""analogLPush"", ""analogRPush""];
    if (!variable_global_exists(""obrMode""))
        global.obrMode = """";
    if (!variable_global_exists(""obrSeen""))
        global.obrSeen = {};
    if (!variable_global_exists(""obrOptions""))
        global.obrOptions = false;
    if (instance_exists(oMenu))
    {
        ObrBoxers();
        with (oMenu)
            ObrOptions();
    }
    var _mode = ObrMode();
    if (variable_global_exists(""controllerConfig1""))
        _mode += "" "" + string(global.controllerConfig1);
    else
        _mode += "" 4"";
    for (var i = 0; i < array_length(_verbs); i++)
    {
        var _seen = variable_struct_get(global.obrSeen, _verbs[i]);
        if (!is_undefined(_seen))
        {
            if ((current_time - _seen) < 300)
                _mode += "" "" + _verbs[i];
        }
    }
    if (variable_global_exists(""obrEdits""))
        _mode += "" edit"" + string(global.obrEdits);
    if (_mode == global.obrMode)
        exit;
    global.obrMode = _mode;
    var _file = file_text_open_write(""obr_mode.txt"");
    file_text_write_string(_file, _mode);
    file_text_close(_file);
}

function ObrOptions()
{
    static _name = ""TOUCH CONTROLS"";
    if (!is_array(options))
        exit;
    var _last = array_length(options) - 1;
    if (options[_last] != _name)
    {
        array_push(options, _name);
        _last++;
    }
    var _open = state == ""options"" && !displayCredits && !confirmDisplay;
    if (_open && global.obrOptions && optionsIndex == _last && input_check_pressed(""accept""))
    {
        audio_play_sound(snd_select, 10, false, global.UIGain);
        global.obrEdits = variable_global_exists(""obrEdits"") ? (global.obrEdits + 1) : 1;
    }
    global.obrOptions = _open;
}

function ObrDefaults()
{
    if (!variable_global_exists(""controllerConfig1""))
        global.controllerConfig1 = 4;
    if (!variable_global_exists(""controllerConfig2""))
        global.controllerConfig2 = 4;
}

function ObrBoxers()
{
    if (variable_global_exists(""obrBoxers""))
        exit;
    global.obrBoxers = true;
    if (!file_exists(""obr_boxers.json"") || file_exists(""obr_boxers_done.txt""))
        exit;
    var _buffer = buffer_load(""obr_boxers.json"");
    var _boxers = json_parse(buffer_read(_buffer, buffer_text));
    buffer_delete(_buffer);
    for (var i = 0; i < array_length(_boxers); i++)
    {
        var _known = false;
        for (var j = 0; j < array_length(global.customFighters); j++)
        {
            if (global.customFighters[j].nameID == _boxers[i].nameID)
                _known = true;
        }
        if (!_known)
            array_push(global.customFighters, _boxers[i]);
    }
    CustomFightersInit();
    saveSettings();
    var _file = file_text_open_write(""obr_boxers_done.txt"");
    file_text_write_string(_file, ""1"");
    file_text_close(_file);
}
";

var group = new CodeImportGroup(Data);
group.QueueReplace("gml_GlobalScript_ObrTouch", script);
group.QueueAppend(Step, "\nObrModeTick();\n");

const string Texts = "gml_GlobalScript_Localization";
const string Split = "function __LocSplitTabs(arg0)\n{\n";
group.ThrowOnNoOpFindReplace = true;
group.QueueFindReplace(Texts, Split, Split + "    return string_split(arg0, \"\\t\");\n");
group.QueueFindReplace("gml_Object_oInit_Create_0", "loadSettings();\n", "ObrDefaults();\nloadSettings();\n");

const string Icons = "gml_GlobalScript_customInputScript";
foreach (var name in new[] { "Icon", "IconSprite" })
{
    string head = "function " + name + "(arg0, arg1 = 0)\n{\n";
    group.QueueFindReplace(Icons, head, head + "    ObrPrompt(arg0);\n");
}

// The numbers are the engine's own for Android. Types: 0 a button, 1 an axis, 2 a hat. The touch pad has its triggers
// as buttons; a controller has them as axes that rest at -1, or at 0 before they are first moved.
const string Pads = "gml_GlobalScript___input_gamepad_set_mapping";
group.QueueFindReplace(Pads, "    if (xinput)\n", @"    if (xinput)
    {
        var _buttons = [[32769, 0, ""a""], [32770, 1, ""b""], [32771, 2, ""x""], [32772, 3, ""y""], [32777, 4, ""back""], [32778, 6, ""start""], [32779, 7, ""leftstick""], [32780, 8, ""rightstick""], [32773, 9, ""leftshoulder""], [32774, 10, ""rightshoulder""]];
        for (var b = 0; b < array_length(_buttons); b++)
            set_mapping(_buttons[b][0], _buttons[b][1], 0, _buttons[b][2]);
        var _hats = [[32781, 1, ""dpup""], [32784, 2, ""dpright""], [32782, 4, ""dpdown""], [32783, 8, ""dpleft""]];
        for (var h = 0; h < array_length(_hats); h++)
        {
            var _hat = set_mapping(_hats[h][0], 0, 2, _hats[h][2]);
            _hat.hat_mask = _hats[h][1];
        }
        set_mapping(32785, 0, 1, ""leftx"");
        set_mapping(32786, 1, 1, ""lefty"");
        set_mapping(32787, 2, 1, ""rightx"");
        set_mapping(32788, 3, 1, ""righty"");
        if ((axis_count - (2 * hat_count)) >= 6)
        {
            var _left = set_mapping(32775, 4, 1, ""lefttrigger"");
            _left.clamp_positive = true;
            var _right = set_mapping(32776, 5, 1, ""righttrigger"");
            _right.clamp_positive = true;
        }
        else
        {
            set_mapping(32775, 17, 0, ""lefttrigger"");
            set_mapping(32776, 18, 0, ""righttrigger"");
        }
        exit;
    }
    if (xinput)
");
group.Import();

using (var worker = new TextureWorker())
using (var gloves = worker.GetTextureFor(Data.Sprites.ByName("Gloves_Hanging").Textures[0].Texture, "icon", true))
{
    gloves.Crop(new MagickGeometry(312, 235, 780, 780));
    gloves.ResetPage();
    gloves.Resize(432, 432);
    gloves.Modulate(new Percentage(175), new Percentage(115));
    gloves.Write(Path.Combine(Path.GetDirectoryName(FilePath), "obr_icon.png"), MagickFormat.Png);
}
