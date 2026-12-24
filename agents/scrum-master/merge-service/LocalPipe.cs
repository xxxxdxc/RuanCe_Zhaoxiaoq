using System;
using System.ComponentModel;
using System.IO;
using System.IO.Pipes;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Text;
using System.Threading;
using Microsoft.Win32.SafeHandles;

public static class SmLocalPipe
{
    private const uint Duplex = 3;
    private const uint FirstInstance = 0x00080000;
    private const uint Overlapped = 0x40000000;
    private const uint RejectRemote = 8;
    private const int MaxFrame = 2048;
    private static readonly Encoding Utf8 = new UTF8Encoding(false, true);

    [StructLayout(LayoutKind.Sequential)]
    private struct SecurityAttributes
    {
        public int Length;
        public IntPtr Descriptor;
        public int Inherit;
    }

    [DllImport("advapi32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern bool ConvertStringSecurityDescriptorToSecurityDescriptor(
        string sddl, uint revision, out IntPtr descriptor, IntPtr size);

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    private static extern SafePipeHandle CreateNamedPipe(
        string name, uint openMode, uint pipeMode, uint maxInstances,
        uint outBuffer, uint inBuffer, uint timeout, ref SecurityAttributes attributes);

    [DllImport("kernel32.dll")]
    private static extern IntPtr LocalFree(IntPtr pointer);

    public static NamedPipeServerStream Create(string name, string serviceSid, string clientSid)
    {
        var owner = new SecurityIdentifier(serviceSid);
        var client = new SecurityIdentifier(clientSid);
        // Client read/write data, attributes and synchronization. Exclude CreateNewInstance.
        string sddl = $"O:{owner}D:P(A;;GA;;;{owner})(A;;0x12019b;;;{client})";
        if (!ConvertStringSecurityDescriptorToSecurityDescriptor(sddl, 1, out var descriptor, IntPtr.Zero))
            throw new Win32Exception(Marshal.GetLastWin32Error());
        try
        {
            var attributes = new SecurityAttributes
            {
                Length = Marshal.SizeOf<SecurityAttributes>(),
                Descriptor = descriptor
            };
            var handle = CreateNamedPipe(@"\\.\pipe\" + name, Duplex | FirstInstance | Overlapped,
                RejectRemote, 1, 4096, 4096, 0, ref attributes);
            if (handle.IsInvalid)
            {
                int error = Marshal.GetLastWin32Error();
                handle.Dispose();
                throw new Win32Exception(error);
            }
            try { return new NamedPipeServerStream(PipeDirection.InOut, true, false, handle); }
            catch { handle.Dispose(); throw; }
        }
        finally { LocalFree(descriptor); }
    }

    public static string PeerSid(NamedPipeServerStream pipe)
    {
        string sid = null;
        pipe.RunAsClient(() =>
        {
            using (var identity = WindowsIdentity.GetCurrent(true))
                sid = identity?.User?.Value;
        });
        return sid;
    }

    public static string ServerOwnerSid(NamedPipeClientStream pipe)
    {
        return pipe.GetAccessControl().GetOwner(typeof(SecurityIdentifier)).Value;
    }

    public static string Read(PipeStream pipe, int seconds)
    {
        using (var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(seconds)))
        {
            var header = new byte[4];
            pipe.ReadExactlyAsync(header.AsMemory(), timeout.Token).AsTask().GetAwaiter().GetResult();
            int size = System.Buffers.Binary.BinaryPrimitives.ReadInt32LittleEndian(header);
            if (size < 1 || size > MaxFrame)
                throw new InvalidDataException();
            var payload = new byte[size];
            pipe.ReadExactlyAsync(payload.AsMemory(), timeout.Token).AsTask().GetAwaiter().GetResult();
            return Utf8.GetString(payload);
        }
    }

    public static void Write(PipeStream pipe, string value)
    {
        var payload = Utf8.GetBytes(value);
        if (payload.Length > MaxFrame)
            throw new InvalidDataException();
        var frame = new byte[4 + payload.Length];
        System.Buffers.Binary.BinaryPrimitives.WriteInt32LittleEndian(frame, payload.Length);
        payload.CopyTo(frame, 4);
        using (var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5)))
            pipe.WriteAsync(frame.AsMemory(), timeout.Token).AsTask().GetAwaiter().GetResult();
    }
}
