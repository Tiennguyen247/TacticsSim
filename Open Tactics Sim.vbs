Set fso = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")

repoDir = fso.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = repoDir
jarPath = repoDir & "\out\tactics-sim.jar"

If Not fso.FileExists(jarPath) Then
    buildExit = shell.Run("powershell.exe -NoProfile -ExecutionPolicy Bypass -File """ & repoDir & "\build-jar.ps1""", 0, True)
    If buildExit <> 0 Then
        MsgBox "Failed to build tactics-sim.jar. Run build-jar.ps1 in PowerShell to inspect errors.", vbCritical, "TacticsSim Build Error"
        WScript.Quit buildExit
    End If
End If

shell.Run "javaw.exe -jar """ & jarPath & """", 0, False