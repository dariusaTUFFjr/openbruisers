// Puts the scripts from the folder named by OBR_CODE in, and renames boxers by its names.tsv.
using System;
using System.IO;
using System.Linq;
using UndertaleModLib.Compiler;

EnsureDataLoaded();
string dir = Environment.GetEnvironmentVariable("OBR_CODE");
var group = new CodeImportGroup(Data);
foreach (string file in Directory.GetFiles(dir, "*.gml").OrderBy(f => f, StringComparer.Ordinal))
    group.QueueReplace(Path.GetFileNameWithoutExtension(file), File.ReadAllText(file));
group.Import();

// The same text is stored once, so the mods that ask for a boxer by name see the new name too.
var names = File.ReadAllLines(Path.Combine(dir, "names.tsv")).Select(l => l.Split('\t')).ToDictionary(p => p[0], p => p[1]);
int renamed = 0;
foreach (var text in Data.Strings)
{
    if (text.Content != null && names.TryGetValue(text.Content, out string name))
    {
        text.Content = name;
        renamed++;
    }
}
if (renamed != names.Count) throw new Exception($"renamed {renamed} of {names.Count} boxers");
