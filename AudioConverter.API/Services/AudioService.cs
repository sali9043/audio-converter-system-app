using System.Text.RegularExpressions;
using Xabe.FFmpeg;

namespace AudioConverter.API.Services
{
    public class AudioService : IAudioService
    {
        private readonly ILogger<AudioService> _logger;
        private readonly IConfiguration _configuration;
        private readonly string _storagePath;

        public AudioService(ILogger<AudioService> logger, IConfiguration configuration)
        {
            _logger = logger;
            _configuration = configuration;
            _storagePath = _configuration["FFmpegConfig:TempStoragePath"] ?? "temp/audio";

            var ffmpegPath = _configuration["FFmpegConfig:ExecutablesPath"];
            if (!string.IsNullOrEmpty(ffmpegPath))
            {
                FFmpeg.SetExecutablesPath(ffmpegPath);
            }
        }

        public async Task<string> ConvertAsync(string inputPath, string targetFormat, string? bitrate)
        {
            targetFormat = Sanitize(targetFormat);
            bitrate = bitrate != null ? Sanitize(bitrate) : null;

            var outputPath = GetOutputPath(inputPath, targetFormat);
            
            _logger.LogInformation("Converting {Input} to {Output} with bitrate {Bitrate}", inputPath, outputPath, bitrate ?? "default");

            IConversion conversion = await FFmpeg.Conversions.FromSnippet.Convert(inputPath, outputPath);
            
            if (!string.IsNullOrEmpty(bitrate))
            {
                conversion.AddParameter($"-b:a {bitrate}");
            }

            await conversion.Start();
            return outputPath;
        }

        public async Task<string> TrimAsync(string inputPath, double start, double end, bool fadeIn, bool fadeOut)
        {
            // Persona: Target codec must be libvorbis (.ogg) for seamless looping.
            var targetFormat = "ogg"; 
            var outputPath = GetOutputPath(inputPath, targetFormat);
            var duration = end - start;

            _logger.LogInformation("Trimming {Input} to {Output} (Start: {Start}, End: {End})", inputPath, outputPath, start, end);

            // Persona: Use output seeking (-ss after input) for accurate cutting.
            // We use AddParameter to ensure -ss is placed correctly after -i.
            IConversion conversion = FFmpeg.Conversions.New()
                .AddInput(inputPath)
                .AddParameter($"-ss {start:F3}") // Output seeking
                .SetDuration(TimeSpan.FromSeconds(duration))
                .SetAudioCodec(AudioCodec.libvorbis)
                .AddParameter("-q:a 4") // Quality level 4 for OGG
                .SetOverwriteOutput(true)
                .SetOutputPath(outputPath);

            if (fadeIn)
            {
                conversion.AddParameter("-af \"afade=t=in:ss=0:d=2\""); // 2s fade in
            }
            if (fadeOut)
            {
                conversion.AddParameter($"-af \"afade=t=out:st={duration - 2:F3}:d=2\""); // 2s fade out
            }

            await conversion.Start();
            return outputPath;
        }

        public async Task<string> CompressMcuAsync(string inputPath)
        {
            // Persona: Downmix to Mono (-ac 1), Downsample to 16kHz (-ar 16000), 24kbps MP3.
            var targetFormat = "mp3";
            var outputPath = GetOutputPath(inputPath, targetFormat);

            _logger.LogInformation("Compressing {Input} for MCU to {Output}", inputPath, outputPath);

            IConversion conversion = FFmpeg.Conversions.New()
                .AddInput(inputPath)
                .AddParameter("-ac 1")       // Mono
                .AddParameter("-ar 16000")   // 16kHz
                .AddParameter("-b:a 24k")    // 24kbps
                .SetAudioCodec(AudioCodec.libmp3lame)
                .SetOverwriteOutput(true)
                .SetOutputPath(outputPath);

            await conversion.Start();
            return outputPath;
        }

        private string GetOutputPath(string inputPath, string extension)
        {
            var fileName = Path.GetFileNameWithoutExtension(inputPath);
            return Path.Combine(_storagePath, $"{fileName}_proc.{extension}");
        }

        private string Sanitize(string input)
        {
            // Allow only alphanumeric characters, dots, and common suffix characters (k, m)
            return Regex.Replace(input, @"[^a-zA-Z0-9\.]", "");
        }
    }
}
