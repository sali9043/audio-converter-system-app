using Microsoft.AspNetCore.Http;
using System.ComponentModel.DataAnnotations;

namespace AudioConverter.API.Models
{
    public class AudioConvertRequest
    {
        [Required]
        public IFormFile File { get; set; } = null!;

        [Required]
        public string TargetFormat { get; set; } = null!;

        public string? Bitrate { get; set; }
    }
}
