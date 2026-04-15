namespace AudioConverter.API.Services
{
    public interface IAudioService
    {
        /// <summary>
        /// Converts an audio file to the target format with specified bitrate.
        /// </summary>
        Task<string> ConvertAsync(string inputPath, string targetFormat, string? bitrate);

        /// <summary>
        /// Trims an audio file to specific timestamps and adds optional fades.
        /// Optimizes for ringtones (.ogg, libvorbis).
        /// </summary>
        Task<string> TrimAsync(string inputPath, double start, double end, bool fadeIn, bool fadeOut);

        /// <summary>
        /// Heavily compresses an audio file for microcontroller usage (16kHz, Mono, 24kbps).
        /// </summary>
        Task<string> CompressMcuAsync(string inputPath);
    }
}
