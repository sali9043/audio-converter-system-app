using AudioConverter.API.Models;
using Microsoft.AspNetCore.Mvc;

namespace AudioConverter.API.Controllers
{
    [ApiController]
    [Route("api/v1/[controller]")]
    public class AudioController : ControllerBase
    {
        private readonly ILogger<AudioController> _logger;
        private readonly IConfiguration _configuration;
        private readonly IAudioService _audioService;

        public AudioController(ILogger<AudioController> logger, IConfiguration configuration, IAudioService audioService)
        {
            _logger = logger;
            _configuration = configuration;
            _audioService = audioService;
        }

        [HttpPost("convert")]
        [Consumes("multipart/form-data")]
        public async Task<IActionResult> Convert([FromForm] AudioConvertRequest request)
        {
            if (request.File == null || request.File.Length == 0)
                return BadRequest("Invalid audio file.");

            _logger.LogInformation("Processing conversion request for {FileName} to {Format}", 
                request.File.FileName, request.TargetFormat);

            var tempInputPath = await SaveToTempStorageAsync(request.File);
            try
            {
                var outputPath = await _audioService.ConvertAsync(tempInputPath, request.TargetFormat, request.Bitrate);
                return ServeAndCleanup(outputPath, tempInputPath);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Error converting file");
                CleanupFiles(tempInputPath);
                return StatusCode(500, "An error occurred during conversion.");
            }
        }

        [HttpPost("trim")]
        [Consumes("multipart/form-data")]
        public async Task<IActionResult> Trim([FromForm] AudioTrimRequest request)
        {
            if (request.File == null || request.File.Length == 0)
                return BadRequest("Invalid audio file.");

            if (request.StartTime >= request.EndTime)
                return BadRequest("StartTime must be less than EndTime.");

            _logger.LogInformation("Processing trim request for {FileName} from {Start} to {End}", 
                request.File.FileName, request.StartTime, request.EndTime);

            var tempInputPath = await SaveToTempStorageAsync(request.File);
            try
            {
                var outputPath = await _audioService.TrimAsync(tempInputPath, request.StartTime, request.EndTime, request.FadeIn, request.FadeOut);
                return ServeAndCleanup(outputPath, tempInputPath);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Error trimming file");
                CleanupFiles(tempInputPath);
                return StatusCode(500, "An error occurred during trimming.");
            }
        }

        [HttpPost("compress-mcu")]
        [Consumes("multipart/form-data")]
        public async Task<IActionResult> CompressMcu([FromForm] AudioMcuCompressRequest request)
        {
            if (request.File == null || request.File.Length == 0)
                return BadRequest("Invalid audio file.");

            _logger.LogInformation("Processing MCU compression request for {FileName}", request.File.FileName);

            var tempInputPath = await SaveToTempStorageAsync(request.File);
            try
            {
                var outputPath = await _audioService.CompressMcuAsync(tempInputPath);
                return ServeAndCleanup(outputPath, tempInputPath);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "Error compressing file for MCU");
                CleanupFiles(tempInputPath);
                return StatusCode(500, "An error occurred during MCU compression.");
            }
        }

        private IActionResult ServeAndCleanup(string outputPath, string inputPath)
        {
            // Clean up the input file immediately
            CleanupFiles(inputPath);

            var fileBytes = System.IO.File.ReadAllBytes(outputPath);
            var contentType = "application/octet-stream";
            var fileName = Path.GetFileName(outputPath);

            // Clean up the output file after reading it
            CleanupFiles(outputPath);

            return File(fileBytes, contentType, fileName);
        }

        private void CleanupFiles(params string[] paths)
        {
            foreach (var path in paths)
            {
                try
                {
                    if (System.IO.File.Exists(path))
                        System.IO.File.Delete(path);
                }
                catch (Exception ex)
                {
                    _logger.LogWarning("Failed to delete temp file {Path}: {Message}", path, ex.Message);
                }
            }
        }

        private async Task<string> SaveToTempStorageAsync(IFormFile file)
        {
            var storagePath = _configuration["FFmpegConfig:TempStoragePath"] ?? "temp/audio";
            if (!Directory.Exists(storagePath))
            {
                Directory.CreateDirectory(storagePath);
            }

            var fileName = $"{Guid.NewGuid()}{Path.GetExtension(file.FileName)}";
            var filePath = Path.Combine(storagePath, fileName);

            // Use asynchronous streams to copy the file to disk without memory bloat
            using (var stream = new FileStream(filePath, FileMode.Create, FileAccess.Write, FileShare.None, 4096, useAsync: true))
            {
                await file.CopyToAsync(stream);
            }

            return filePath;
        }
    }
}
