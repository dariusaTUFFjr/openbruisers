// Writes every script of a data.win as text into the folder named by OBR_CODE.
using System;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using UndertaleModLib.Decompiler;

EnsureDataLoaded();
string dir = Environment.GetEnvironmentVariable("OBR_CODE");
Directory.CreateDirectory(dir);
var context = new GlobalDecompileContext(Data);
var settings = Data.ToolInfo.DecompilerSettings;
Parallel.ForEach(Data.Code.Where(c => c != null && c.ParentEntry == null).ToList(), new ParallelOptions { MaxDegreeOfParallelism = 4 }, code =>
    File.WriteAllText(Path.Combine(dir, code.Name.Content + ".gml"),
        new Underanalyzer.Decompiler.DecompileContext(context, code, settings).DecompileToString()));
